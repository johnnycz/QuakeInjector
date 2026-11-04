package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.EngineGameDirs;
import de.haukerehfeld.quakeinjector.model.Mod;
import de.haukerehfeld.quakeinjector.model.OfficialExpansion;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.Requirement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A package whose command line loads a mod's game directory ({@code -game copper}) and that puts its
 * own files there needs the mod as a prerequisite, otherwise installing it gives a folder with maps but
 * without the mod. A directory belongs to the name most of the packages providing something put their
 * files in ({@code copper/}: Copper), counting only packages tagged {@code type=mod} if there are any,
 * so a map pack providing its own name in a mod's directory doesn't own it. Not reported: the mod's own packages, a package with a prerequisite
 * that provides the name or puts files into the directory, another version of the mod itself (most of its
 * files are the providers'), official expansions, {@code id1}; nor a package
 * that puts nothing into the directory: {@link GameDirCheck} reports that.
 */
final class UndeclaredModDependencyCheck {
	/** Game directory to the release group most of whose packages put files there. */
	private final Map<String, String> owners;
	/** ReleaseGroupId to the files (lower case) of the packages in the group. */
	private final Map<String, Set<String>> releaseGroupFiles = new HashMap<>();

	UndeclaredModDependencyCheck(Iterable<? extends Requirement> requirements) {
		// per directory: what packages tagged type=mod provide there, and what all providers do
		Map<String, Map<String, Integer>> mods = new HashMap<>();
		Map<String, Map<String, Integer>> all = new HashMap<>();
		for (Requirement r : requirements) {
			if (r instanceof Package pkg && !pkg.getRelease().provides().isEmpty()) {
				String name = pkg.getRelease().provides().get(0).releaseGroupId();
				Set<String> files = releaseGroupFiles.computeIfAbsent(name, n -> new HashSet<>());
				for (String path : PackageFiles.paths(pkg)) {
					files.add(path.toLowerCase(Locale.ROOT));
				}
				for (String dir : gameDirs(pkg)) {
					all.computeIfAbsent(dir, d -> new HashMap<>()).merge(name, 1, Integer::sum);
					if (pkg.getTypes().contains("mod")) {
						mods.computeIfAbsent(dir, d -> new HashMap<>()).merge(name, 1, Integer::sum);
					}
				}
			}
		}
		owners = new HashMap<>();
		for (Map.Entry<String, Map<String, Integer>> e : all.entrySet()) {
			String dir = e.getKey();
			if (dir.equals(EngineGameDirs.ID1) || OfficialExpansion.forId(dir).isPresent()) {
				continue;
			}
			// a map pack providing its own name in a mod's directory (nullbear2 in alk1.1/) doesn't own it
			Map<String, Integer> counts = mods.getOrDefault(dir, e.getValue());
			owners.put(dir, counts.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey());
		}
	}

	List<DatabaseFinding> check(Package pkg) {
		List<DatabaseFinding> findings = new ArrayList<>();
		List<String> ownDirs = gameDirs(pkg);
		for (String dir : EngineGameDirs.requested(pkg.getCommandline())) {
			String name = owners.get(dir);
			if (name == null || !ownDirs.contains(dir) || pkg.getRelease().inReleaseGroup(name)
				|| aPrerequisiteBrings(pkg, name, dir) || isAVersionOf(pkg, name)) {
				continue;
			}
			findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.UNDECLARED_MOD_DEPENDENCY,
				"the command line loads " + dir + "/ and the package puts files there, but no prerequisite brings "
					+ displayName(name)));
		}
		return findings;
	}

	private static boolean aPrerequisiteBrings(Package pkg, String name, String dir) {
		for (Package p : PackageFiles.withPrerequisites(pkg)) {
			if (p != pkg && (p.getRelease().inReleaseGroup(name) || gameDirs(p).contains(dir))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether most of the package's files are also in the packages providing {@code name}: another
	 * version of the mod itself, just without a provides tag (an older Tomb of Thunder release).
	 */
	private boolean isAVersionOf(Package pkg, String name) {
		Set<String> theirs = releaseGroupFiles.getOrDefault(name, Set.of());
		List<String> ours = PackageFiles.paths(pkg);
		long shared = ours.stream().filter(path -> theirs.contains(path.toLowerCase(Locale.ROOT))).count();
		return !ours.isEmpty() && shared * 2 >= ours.size();
	}

	private static String displayName(String name) {
		Mod mod = Mod.of(name);
		return mod != null && mod.isWellKnown() ? mod.fullName() + " (" + name + ")" : name;
	}

	/** The game directories the package's files go into, lower case, each once. */
	private static List<String> gameDirs(Package pkg) {
		List<String> dirs = new ArrayList<>();
		for (String path : PackageFiles.paths(pkg)) {
			String dir = PackageFiles.gameDir(path);
			if (dir != null && !dirs.contains(dir)) {
				dirs.add(dir);
			}
		}
		return dirs;
	}
}
