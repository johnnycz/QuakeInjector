package de.haukerehfeld.quakeinjector.guimodel;

import de.haukerehfeld.quakeinjector.model.Mod;
import de.haukerehfeld.quakeinjector.model.ModLabels;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The value of the Mod column, two parts shown side by side: the package type (episode, mapjam,
 * speedmap; a neutral badge with a short name, e.g. "ep") and the mod (a recognized mod: a colored
 * badge; "custom"; or nothing). Sorts by the mod's shown text A-Z in any case, then by the type (none
 * first); packages with only a type after those with a mod, empty cells last. {@link #toString} is what the
 * table's filter matches: the short and full names of both parts.
 *
 * @param kind the mod part
 * @param id the mod's id (picks the badge color) for {@link Kind#MOD}; null otherwise
 * @param shortName the mod part's text; "" for {@link Kind#NONE}
 * @param fullName the mod part's tooltip; "" for {@link Kind#NONE}
 * @param type one of {@link ModLabels#TYPES}, or null
 */
public record ModBadge(Kind kind, String id, String shortName, String fullName, String type) implements Comparable<ModBadge> {
	public enum Kind { MOD, CUSTOM, NONE }

	public static final ModBadge CUSTOM = new ModBadge(Kind.CUSTOM, null, "custom",
		"Its own game directory or a less common mod", null);
	public static final ModBadge NONE = new ModBadge(Kind.NONE, null, "", "", null);

	private static final Map<String, String> TYPE_SHORT_NAMES = Map.of(
		"episode", "ep",
		"mapjam", "jam",
		"speedmap", "sm");

	private static final Map<String, String> TYPE_NAMES = Map.of(
		"episode", "Episode: several maps in one package",
		"mapjam", "Map jam: maps by several mappers, made for a jam",
		"speedmap", "Speedmap: made in a short time, often a pack of several");

	private static final Comparator<ModBadge> ORDER = Comparator
		.comparing((ModBadge b) -> b.kind == Kind.NONE && b.type == null)
		.thenComparing(b -> b.kind == Kind.NONE)
		.thenComparing(ModBadge::shortName, String.CASE_INSENSITIVE_ORDER)
		.thenComparing(ModBadge::typeShortName, String.CASE_INSENSITIVE_ORDER);

	public ModBadge(Kind kind, String id, String shortName, String fullName) {
		this(kind, id, shortName, fullName, null);
	}

	/** The short names of the well-known mods and "custom", so the view can make the column wide enough. */
	public static List<String> modShortNames() {
		List<String> names = new ArrayList<>(Mod.knownShortNames());
		names.add(CUSTOM.shortName);
		return names;
	}

	/** The short names of the types. */
	public static List<String> typeShortNames() {
		return List.copyOf(TYPE_SHORT_NAMES.values());
	}

	static ModBadge of(ModLabels.Label label) {
		String type = label.type();
		return switch (label.kind()) {
			case MOD -> new ModBadge(Kind.MOD, label.mod().id(), label.mod().shortName(), label.mod().fullName(), type);
			case CUSTOM -> type == null ? CUSTOM : CUSTOM.withType(type);
			case NONE -> type == null ? NONE : NONE.withType(type);
		};
	}

	private ModBadge withType(String type) {
		return new ModBadge(kind, id, shortName, fullName, type);
	}

	/** The type's text, e.g. "ep"; "" without a type. */
	public String typeShortName() {
		return type == null ? "" : TYPE_SHORT_NAMES.getOrDefault(type, type);
	}

	/** The type's tooltip; "" without a type. */
	public String typeName() {
		return type == null ? "" : TYPE_NAMES.getOrDefault(type, type);
	}

	/** Both parts' full names, e.g. "Episode: ... - Arcane Dimensions"; null when there is nothing. */
	public String tooltip() {
		if (type == null) {
			return kind == Kind.NONE ? null : fullName;
		}
		return kind == Kind.NONE ? typeName() : typeName() + " - " + fullName;
	}

	@Override
	public int compareTo(ModBadge o) {
		return ORDER.compare(this, o);
	}

	@Override
	public String toString() {
		StringBuilder text = new StringBuilder();
		if (type != null) {
			text.append(typeShortName()).append(' ').append(typeName());
		}
		if (kind != Kind.NONE) {
			text.append(text.length() > 0 ? " " : "").append(shortName).append(' ').append(fullName);
		}
		return text.toString();
	}
}
