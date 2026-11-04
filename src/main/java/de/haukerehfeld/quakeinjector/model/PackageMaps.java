package de.haukerehfeld.quakeinjector.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The maps of a package and its prerequisites, as the database shows them (the file list and the
 * listed contents of its archives), and whether its {@code startmap=} tags name one of them.
 * Used by the parser to drop tags naming a map that isn't there, and by the database check to report them.
 */
public final class PackageMaps {
	/** How a {@code startmap=} tag fares against the maps. */
	public enum Status {
		/** The map is there. */
		FOUND,
		/** The tag ends in {@code .bsp} and the map without it is there; used without {@code .bsp}. */
		BSP_SUFFIX,
		/**
		 * The map can't be checked: Quake's own maps, or the package or a prerequisite has an archive whose
		 * contents the database doesn't list, or it uses an official expansion. Kept.
		 */
		UNCHECKED,
		/** The map isn't there; dropped. */
		MISSING
	}

	/**
	 * One tag and what is made of it.
	 *
	 * @param tag the tag as written, trimmed
	 * @param usedAs the start map used for it; null if dropped
	 */
	public record Tag(String tag, Status status, String usedAs) {
	}

	private static final Set<String> QUAKE_MAPS = quakeMaps();

	private PackageMaps() {
	}

	/** The package and its prerequisites (a package, or the chosen provider of a release group), also theirs, each once. */
	public static Set<Package> withPrerequisites(Package pkg) {
		Set<Package> result = new LinkedHashSet<>();
		Set<String> seen = new HashSet<>();
		List<Package> todo = new ArrayList<>(List.of(pkg));
		while (!todo.isEmpty()) {
			Package p = todo.remove(todo.size() - 1);
			if (!seen.add(p.getId())) {
				continue;
			}
			result.add(p);
			if (p.getRequirements() != null) {
				for (Requirement r : p.getRequirements()) {
					if (r instanceof Package prerequisite) {
						todo.add(prerequisite);
					} else if (r instanceof ReleaseGroupRequirement group) {
						todo.add(group.getChosen());
					}
				}
			}
		}
		return result;
	}

	/** The package's own files in the Quake directory: its file list, then the listed contents of its archives. */
	public static List<String> ownPaths(Package pkg) {
		List<String> paths = new ArrayList<>();
		if (pkg.getSupposedFileList() != null) {
			for (FileInfo file : pkg.getSupposedFileList()) {
				paths.add(file.getName());
			}
		}
		paths.addAll(pkg.getPakContents().paths());
		return paths;
	}

	/** The names of the maps of the package and its prerequisites ({@link MapPaths#mapName}, lower case). */
	public static Set<String> mapNames(Package pkg) {
		Set<String> maps = new LinkedHashSet<>();
		for (Package p : withPrerequisites(pkg)) {
			for (String path : ownPaths(p)) {
				String name = MapPaths.mapName(path);
				if (name != null) {
					maps.add(name);
				}
			}
		}
		return maps;
	}

	/**
	 * Whether the package or a prerequisite can bring maps the database doesn't show: an archive whose
	 * contents it doesn't list, or an official expansion (a prerequisite or loaded by the command line).
	 */
	public static boolean hasUnknownMaps(Package pkg) {
		if (usesOfficialExpansion(pkg)) {
			return true;
		}
		for (Package p : withPrerequisites(pkg)) {
			if (p.getSupposedFileList() == null) {
				continue;
			}
			for (FileInfo file : p.getSupposedFileList()) {
				String name = file.getName();
				if (name.toLowerCase(Locale.ROOT).endsWith(".pak") && !p.getPakContents().isListed(name)) {
					return true;
				}
			}
		}
		return false;
	}

	/** The package's {@code startmap=} tags ({@link Package#getStartmapTags}), each once (in any case), against its maps. */
	public static List<Tag> checkTags(Package pkg) {
		List<Tag> result = new ArrayList<>();
		if (pkg.getStartmapTags() == null || pkg.getStartmapTags().isEmpty()) {
			return result;
		}
		Set<String> maps = mapNames(pkg);
		boolean unknown = hasUnknownMaps(pkg);
		Set<String> seen = new HashSet<>();
		for (String written : pkg.getStartmapTags()) {
			String tag = written.trim();
			String name = tag.toLowerCase(Locale.ROOT);
			if (tag.isEmpty() || !seen.add(name)) {
				continue;
			}
			String withoutBsp = name.endsWith(".bsp") ? tag.substring(0, tag.length() - ".bsp".length()) : null;
			if (maps.contains(name)) {
				result.add(new Tag(tag, Status.FOUND, tag));
			} else if (withoutBsp != null && maps.contains(withoutBsp.toLowerCase(Locale.ROOT))) {
				result.add(new Tag(tag, Status.BSP_SUFFIX, withoutBsp));
			} else if (unknown || QUAKE_MAPS.contains(name)) {
				result.add(new Tag(tag, Status.UNCHECKED, tag));
			} else {
				result.add(new Tag(tag, Status.MISSING, null));
			}
		}
		return result;
	}

	private static boolean usesOfficialExpansion(Package pkg) {
		for (String dir : EngineGameDirs.requested(pkg.getCommandline())) {
			if (OfficialExpansion.forId(dir).isPresent()) {
				return true;
			}
		}
		if (pkg.getRequirements() != null) {
			for (Requirement r : pkg.getRequirements()) {
				if (r instanceof OfficialExpansionRequirement) {
					return true;
				}
			}
		}
		return false;
	}

	private static Set<String> quakeMaps() {
		Set<String> maps = new HashSet<>(List.of("start", "end"));
		int[] episodeSizes = {8, 7, 7, 8};
		for (int e = 1; e <= episodeSizes.length; e++) {
			for (int m = 1; m <= episodeSizes[e - 1]; m++) {
				maps.add("e" + e + "m" + m);
			}
		}
		for (int i = 1; i <= 6; i++) {
			maps.add("dm" + i);
		}
		return maps;
	}
}
