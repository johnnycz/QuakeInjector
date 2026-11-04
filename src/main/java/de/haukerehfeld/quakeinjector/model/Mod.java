package de.haukerehfeld.quakeinjector.model;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A mod packages are built on, e.g. Arcane Dimensions or Copper. The well-known ones have a short and a
 * full name; any other mod (a {@code mod=} tag, a provided name or a game directory from the database)
 * is shown by its id.
 *
 * @param id lower case, e.g. "ad"; only letters, digits, '_', '.' and '-', so it is safe to show anywhere
 * @param shortName for the table, e.g. "AD"
 * @param fullName e.g. "Arcane Dimensions"
 */
public record Mod(String id, String shortName, String fullName) {
	private static final Pattern SAFE_ID = Pattern.compile("[a-z0-9][a-z0-9_.\\-]*");

	/** The well-known mods, by id. */
	private static final Map<String, Mod> KNOWN = Map.ofEntries(
		known("ad", "AD", "Arcane Dimensions"),
		known("quoth", "Quoth", "Quoth"),
		known("copper", "Copper", "Copper"),
		known("rubicon", "Rubicon", "Rubicon 2"),
		known("hipnotic", "SoA", expansionName("hipnotic")),
		known("rogue", "DoE", expansionName("rogue")),
		known("alkaline", "Alkaline", "Alkaline"),
		known("drake", "Drake", "Drake"),
		known("nehahra", "Nehahra", "Nehahra"),
		known("zer", "Zer", "Zerstoerer: Testament of the Destroyer"),
		known("mg1", "MG1", expansionName("mg1")),
		known("mg3", "MG3", expansionName("mg3")));

	/** Other names the database uses for a well-known mod (tags, game directories). */
	private static final Map<String, String> ALIASES = Map.of(
		"arcanedimensions", "ad",
		"rubicon2", "rubicon",
		"alk", "alkaline",
		"alk1.1", "alkaline",
		"alk1.2", "alkaline");

	/**
	 * The mod with this id or name from the database, in any case.
	 *
	 * @return null for an empty value or one that isn't a plain identifier (it could be shown as HTML)
	 */
	public static Mod of(String name) {
		if (name == null) {
			return null;
		}
		String id = name.trim().toLowerCase(Locale.ROOT);
		id = ALIASES.getOrDefault(id, id);
		Mod known = KNOWN.get(id);
		if (known != null) {
			return known;
		}
		return SAFE_ID.matcher(id).matches() ? new Mod(id, id, id) : null;
	}

	/** Whether this is one of the well-known mods (with its own short and full name). */
	public boolean isWellKnown() {
		return KNOWN.containsKey(id);
	}

	/** The short names of the well-known mods, e.g. to size a column for them. */
	public static List<String> knownShortNames() {
		return KNOWN.values().stream().map(Mod::shortName).sorted().toList();
	}

	private static Map.Entry<String, Mod> known(String id, String shortName, String fullName) {
		return Map.entry(id, new Mod(id, shortName, fullName));
	}

	private static String expansionName(String id) {
		return OfficialExpansion.forId(id).map(OfficialExpansion::name).orElse(id);
	}
}
