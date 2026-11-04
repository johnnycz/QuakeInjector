package de.haukerehfeld.quakeinjector.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which mod each package of a package list is for, and its type, as shown in the table. Two parts:
 * <ul>
 * <li>the mod: one that at least {@link #THRESHOLD} packages of the list are for ({@link Kind#MOD});
 *     a package with only rarer mods (often its own game directory) is {@link Kind#CUSTOM} if it is
 *     tagged {@code type=mod} (it brings its own mod), otherwise it has none, like plain Quake;
 * <li>the type: episode, map jam or speedmap ({@link #TYPES}, the {@code type=} tags), with or without a mod.
 * </ul>
 * <p>
 * The mods a package is for ({@link #candidates}), most telling first: the database's {@code mod=} tag;
 * what its prerequisites provide (or the official expansion they are); the ids of prerequisite packages
 * that provide nothing; the game directories its command line asks for, the last first ({@code -game ad},
 * {@code -quoth}, {@code -nehahra}). The label is the first of them that passes the threshold, so
 * {@code -hipnotic -game quoth} is Quoth and {@code -nehahra -game rotcs} is Nehahra. The threshold counts
 * each package once for every mod it is for.
 */
public final class ModLabels {
	/** How many packages must be for a mod for it to get its own label. */
	public static final int THRESHOLD = 5;

	/**
	 * The package types shown, in the order they win when a package has several ({@code sm228} is
	 * {@code mapjam+mod+speedmap}: a speedmap pack).
	 */
	public static final List<String> TYPES = List.of("speedmap", "mapjam", "episode");

	/** The {@code type=} of a package that brings its own mod (progs); only those can be "custom". */
	private static final String MOD_TYPE = "mod";

	/** The mod part of a label. */
	public enum Kind { MOD, CUSTOM, NONE }

	/**
	 * @param kind the mod part
	 * @param mod the mod for {@link Kind#MOD} and {@link Kind#CUSTOM}; null for {@link Kind#NONE}
	 * @param type one of {@link #TYPES}, or null; independent of the mod part
	 */
	public record Label(Kind kind, Mod mod, String type) {
		public static final Label NONE = new Label(Kind.NONE, null, null);

		public Label(Kind kind, Mod mod) {
			this(kind, mod, null);
		}
	}

	private final Map<String, Label> byPackageId;

	private ModLabels(Map<String, Label> byPackageId) {
		this.byPackageId = byPackageId;
	}

	/** The labels for all packages of the list; the threshold counts the packages of this list. */
	public static ModLabels of(Iterable<Package> packages) {
		Map<Package, List<Mod>> candidates = new LinkedHashMap<>();
		Map<String, Integer> counts = new HashMap<>();
		for (Package pkg : packages) {
			List<Mod> mods = candidates(pkg);
			candidates.put(pkg, mods);
			for (Mod mod : mods) {
				counts.merge(mod.id(), 1, Integer::sum);
			}
		}
		Map<String, Label> labels = new HashMap<>();
		for (Map.Entry<Package, List<Mod>> e : candidates.entrySet()) {
			Label label = label(e.getKey(), e.getValue(), counts);
			if (!label.equals(Label.NONE)) {
				labels.put(e.getKey().getId(), label);
			}
		}
		return new ModLabels(labels);
	}

	/**
	 * The mod part (a mod that passes the threshold; else custom if the package is a mod itself,
	 * {@code type=mod}, and has any mod; else none) and the type.
	 */
	private static Label label(Package pkg, List<Mod> mods, Map<String, Integer> counts) {
		String type = typeOf(pkg);
		for (Mod mod : mods) {
			if (counts.get(mod.id()) >= THRESHOLD) {
				return new Label(Kind.MOD, mod, type);
			}
		}
		if (!mods.isEmpty() && pkg.getTypes().contains(MOD_TYPE)) {
			return new Label(Kind.CUSTOM, mods.get(0), type);
		}
		return new Label(Kind.NONE, null, type);
	}

	/** The first of {@link #TYPES} the package has, or null. */
	private static String typeOf(Package pkg) {
		for (String type : TYPES) {
			if (pkg.getTypes().contains(type)) {
				return type;
			}
		}
		return null;
	}

	/** No labels, for an empty list. */
	public static ModLabels none() {
		return new ModLabels(Map.of());
	}

	public Label labelOf(Package pkg) {
		return byPackageId.getOrDefault(pkg.getId(), Label.NONE);
	}

	/** The mods the package is for, most telling first, each once; empty for plain Quake. */
	public static List<Mod> candidates(Package pkg) {
		Map<String, Mod> mods = new LinkedHashMap<>();
		add(mods, pkg.getModTag());
		List<Requirement> requirements = pkg.getRequirements() == null ? List.of() : pkg.getRequirements();
		for (Requirement r : requirements) {
			add(mods, prerequisiteMod(r));
		}
		for (Requirement r : requirements) {
			if (r instanceof Package prerequisite && prerequisite.getRelease().provides().isEmpty()) {
				add(mods, prerequisite.getId());
			}
		}
		List<String> dirs = new ArrayList<>(EngineGameDirs.requested(pkg.getCommandline()));
		for (int i = dirs.size() - 1; i >= 0; i--) {
			add(mods, dirs.get(i));
		}
		return List.copyOf(mods.values());
	}

	private static void add(Map<String, Mod> mods, String name) {
		Mod mod = Mod.of(name);
		if (mod != null) {
			mods.putIfAbsent(mod.id(), mod);
		}
	}

	/** The mod a prerequisite stands for; null for a package in no release group or a missing one. */
	private static String prerequisiteMod(Requirement r) {
		if (r instanceof ReleaseGroupRequirement group) {
			return group.getReleaseGroupId();
		}
		if (r instanceof OfficialExpansionRequirement expansion) {
			return expansion.getId();
		}
		if (r instanceof Package pkg && !pkg.getRelease().provides().isEmpty()) {
			return pkg.getRelease().provides().get(0).releaseGroupId();
		}
		return null;
	}
}
