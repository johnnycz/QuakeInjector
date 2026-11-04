package de.haukerehfeld.quakeinjector.model;

import java.util.List;

/**
 * What the package database says about a package's place among its versions: the release groups it is in,
 * with its version in each ({@code provides='<releaseGroupId>=<version>'} tags; the database has at most
 * one per package), whether it is the current main package of its release group
 * ({@code current_main_group_package=yes}) and whether it is a patch ({@code patch=yes}).
 * <p>
 * The database's {@code release_group=} and {@code version=} tags are not used: a package without a
 * {@code provides=} tag is in no release group.
 *
 * @param provides the release groups with the versions, in the order of the tags
 */
public record PackageRelease(List<Provides> provides, boolean currentMainOfGroup, boolean patch) {
	public static final PackageRelease NONE = new PackageRelease(List.of(), false, false);

	public PackageRelease {
		provides = List.copyOf(provides);
	}

	/** Whether the package is in release group {@code releaseGroupId}. */
	public boolean inReleaseGroup(String releaseGroupId) {
		return versionOf(releaseGroupId) != null;
	}

	/** The package's version in release group {@code releaseGroupId}, "" without one; null if it isn't in it. */
	public String versionOf(String releaseGroupId) {
		for (Provides p : provides) {
			if (p.releaseGroupId().equals(releaseGroupId)) {
				return p.version();
			}
		}
		return null;
	}

	/**
	 * A release group and the package's version in it.
	 *
	 * @param version "" if the tag has none
	 */
	public record Provides(String releaseGroupId, String version) {
		/**
		 * Reads the value of a {@code provides=} tag, e.g. {@code 'drake=2.0'}: quotes around it are
		 * optional; without "=" all of it is the releaseGroupId.
		 *
		 * @return null for an empty value
		 */
		public static Provides parse(String tagValue) {
			String value = tagValue.trim();
			if (value.length() >= 2 && value.startsWith("'") && value.endsWith("'")) {
				value = value.substring(1, value.length() - 1).trim();
			}
			int eq = value.indexOf('=');
			String releaseGroupId = (eq < 0 ? value : value.substring(0, eq)).trim();
			String version = eq < 0 ? "" : value.substring(eq + 1).trim();
			return releaseGroupId.isEmpty() ? null : new Provides(releaseGroupId, version);
		}
	}
}
