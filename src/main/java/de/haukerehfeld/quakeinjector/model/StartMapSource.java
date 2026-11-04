package de.haukerehfeld.quakeinjector.model;

/**
 * Where a package's start maps ({@link Package#getStartmaps}) come from. Without {@code startmap=}
 * tags the parser picks them from the package's own maps (loose and in listed archives), in this
 * enum's order of rules.
 */
public enum StartMapSource {
	/** The database's {@code startmap=} tags. */
	TAG,
	/** No tag; the package's only map. */
	SINGLE_MAP,
	/** No tag, several maps; those with "start" in their name. */
	START_NAMED,
	/** No tag, several maps, none with "start" in its name; the one named after the package id. */
	PACKAGE_ID,
	/** No tag, several maps, none of the above; all of them, as nothing tells which one starts. */
	ALL_MAPS,
	/** No tag and no maps; the package id, which may or may not be a map. */
	NO_MAPS
}
