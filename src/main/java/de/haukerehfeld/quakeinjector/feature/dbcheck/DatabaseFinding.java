package de.haukerehfeld.quakeinjector.feature.dbcheck;

/**
 * A logical error in one package of the database.
 *
 * @param packageId the package the error is in
 * @param kind which check found it
 * @param message what is wrong, for the user
 */
public record DatabaseFinding(String packageId, Kind kind, String message) {
	/** The kinds of findings, in the order of the report's sections. */
	public enum Kind {
		/** {@link MapLocationCheck} */
		MAP_LOCATION("Map outside a maps folder",
			"A .bsp map isn't in <game dir>/maps/, so the engine can't load it."),
		/** {@link GameDirCheck} */
		GAME_DIR("Command line and game directory don't match",
			"Maps are in a game directory the command line doesn't load (missing -game), or the command line"
				+ " asks for a directory that neither the package nor its prerequisites install."),
		/** {@link StartMapCheck} */
		START_MAP("Start map missing or unclear",
			"A startmap= tag names a map with no maps/<name>.bsp in the package or its prerequisites (loose or in"
				+ " a listed .pak), so the app drops it, or ends in .bsp, so the app uses it without; when no tag is"
				+ " left, the app picks the start map from the package's maps. Also: no usable tag and several maps,"
				+ " none with \"start\" in its name or named after the package, so all are offered."),
		/** {@link SafePathCheck} */
		UNSAFE_PATH("Path outside the Quake directory",
			"A file would be written outside the Quake directory, so installing the package fails."),
		/** {@link PrerequisiteCheck} */
		MISSING_PREREQUISITE("Prerequisite not in the database",
			"A dependency= or depends= names neither a package, nor a name a package provides (in the version"
				+ " range asked for), nor an official expansion,"
				+ " so it can't be installed automatically."),
		/** {@link MissingModTagCheck} */
		MISSING_MOD_TAG("Missing mod= tag",
			"The package has no mod= tag, but its prerequisites or its command line's -game directory show it is"
				+ " built on a well-known mod. (Official expansions and a mod's own packages aren't reported.)"),
		/** {@link UndeclaredModDependencyCheck} */
		UNDECLARED_MOD_DEPENDENCY("Mod directory without dependency",
			"The command line loads a mod's game directory and the package puts files there, but no prerequisite"
				+ " (dependency= or depends=) brings the mod itself, so installing the package alone gives an incomplete mod.");

		private final String title;
		private final String explanation;

		Kind(String title, String explanation) {
			this.title = title;
			this.explanation = explanation;
		}

		/** The section title in the report. */
		public String title() {
			return title;
		}

		/** What the finding means, below the title. */
		public String explanation() {
			return explanation;
		}
	}
}
