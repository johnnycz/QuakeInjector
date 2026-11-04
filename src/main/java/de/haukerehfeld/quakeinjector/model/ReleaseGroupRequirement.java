package de.haukerehfeld.quakeinjector.model;

import de.haukerehfeld.quakeinjector.utils.ChangeListener;

import java.util.Comparator;
import java.util.List;

/**
 * A prerequisite that any of several packages of one release group can satisfy. A package is in the
 * release group named by its {@code provides='<releaseGroupId>=<version>'} tag (the database's
 * {@code release_group=} tag is not used). Three kinds:
 * <ul>
 * <li>{@link #ReleaseGroupRequirement(String, List) A release group} ({@code depends=('quoth')}): any
 *     provider that isn't a patch satisfies it (a patch alone counts only if all providers are
 *     patches). Installing it installs the {@link #getChosen chosen} provider: the current main
 *     package of the group, otherwise the highest version that isn't a patch, otherwise the
 *     highest version.
 * <li>{@link #atLeast A package of a release group named by its filenameId} ({@code dependency=copper_v1_19},
 *     providing {@code copper=1.19}; or the patch {@code ad_v1_70patch1}, providing {@code ad=1.71}):
 *     satisfied by that package itself or by a provider of the group that isn't a patch and has that
 *     version or higher (e.g. Copper 1.30, AD 1.81). Installing it installs the group's chosen provider
 *     if that has the version or higher, otherwise the named package (a patch brings its base along as
 *     its own prerequisite).
 * <li>{@link #inRange A release group in a version range} ({@code depends=('copper>=1.30')}): like a
 *     release group, but only the providers in the range count.
 * </ul>
 * The installed state comes from the providers on every {@link #isInstalled()}; {@link #setInstalled}
 * does nothing.
 */
public class ReleaseGroupRequirement extends SortableRequirement implements Requirement {
	private final String releaseGroupId;
	private final List<Package> providers;
	/** The package named by its filenameId ({@link #atLeast}); null otherwise. */
	private final Package named;
	private final Package chosen;

	/**
	 * A release group.
	 *
	 * @param releaseGroupId also the id of this requirement
	 * @param providers the packages of the group, at least one, in the order of the database
	 */
	public ReleaseGroupRequirement(String releaseGroupId, List<Package> providers) {
		this(releaseGroupId, releaseGroupId, checked(releaseGroupId, providers), null);
	}

	/**
	 * A package of a release group named by its filenameId, which a newer version of the group satisfies too.
	 *
	 * @param named the package, in group {@code releaseGroupId}; its filenameId is the id of this requirement
	 * @param providers all packages of the group, {@code named} among them, in the order of the database
	 */
	public static ReleaseGroupRequirement atLeast(Package named, String releaseGroupId, List<Package> providers) {
		if (!named.getRelease().inReleaseGroup(releaseGroupId)) {
			throw new IllegalArgumentException(named.getId() + " isn't in release group " + releaseGroupId);
		}
		return new ReleaseGroupRequirement(named.getId(), releaseGroupId, checked(releaseGroupId, providers), named);
	}

	/**
	 * A release group in a version range, from the database's {@code depends=} tag (e.g. {@code copper>=1.30},
	 * {@code quoth>=2.0,<2.2}): only providers in the range satisfy it or are installed for it, chosen as for
	 * a release group among them. Its id is the releaseGroupId with the range.
	 *
	 * @param constraints all must hold; empty for any version
	 * @param providers all packages of the group, in the order of the database
	 * @return null if no provider is in the range
	 */
	public static ReleaseGroupRequirement inRange(String releaseGroupId, List<VersionConstraint> constraints,
			List<Package> providers) {
		List<Package> inRange = providers.stream()
			.filter(p -> constraints.stream().allMatch(c -> c.accepts(p.getRelease().versionOf(releaseGroupId))))
			.toList();
		if (inRange.isEmpty()) {
			return null;
		}
		if (constraints.isEmpty()) {
			return new ReleaseGroupRequirement(releaseGroupId, inRange);
		}
		return new ReleaseGroupRequirement(rangeId(releaseGroupId, constraints), releaseGroupId, inRange, null);
	}

	/** e.g. "quoth>=2.0,<2.2" */
	public static String rangeId(String releaseGroupId, List<VersionConstraint> constraints) {
		StringBuilder id = new StringBuilder(releaseGroupId);
		for (int i = 0; i < constraints.size(); i++) {
			id.append(i == 0 ? "" : ",").append(constraints.get(i));
		}
		return id.toString();
	}

	private ReleaseGroupRequirement(String id, String releaseGroupId, List<Package> providers, Package named) {
		super(id);
		this.releaseGroupId = releaseGroupId;
		this.providers = List.copyOf(providers);
		this.named = named;
		Package best = choose(releaseGroupId, this.providers);
		this.chosen = named == null || PackageVersion.compare(versionOf(best), versionOf(named)) >= 0 ? best : named;
	}

	private static List<Package> checked(String releaseGroupId, List<Package> providers) {
		if (providers.isEmpty()) {
			throw new IllegalArgumentException("No package is in release group " + releaseGroupId);
		}
		return providers;
	}

	private static Package choose(String releaseGroupId, List<Package> providers) {
		for (Package p : providers) {
			if (p.getRelease().currentMainOfGroup()) {
				return p;
			}
		}
		Comparator<Package> byVersion = Comparator.comparing(p -> p.getRelease().versionOf(releaseGroupId), PackageVersion.ORDER);
		Package best = null;
		for (Package p : providers) {
			if (!p.getRelease().patch() && (best == null || byVersion.compare(p, best) > 0)) {
				best = p;
			}
		}
		if (best != null) {
			return best;
		}
		for (Package p : providers) {
			if (best == null || byVersion.compare(p, best) > 0) {
				best = p;
			}
		}
		return best;
	}

	private String versionOf(Package p) {
		return p.getRelease().versionOf(releaseGroupId);
	}

	/** The release group, from the providers' {@code provides=} tags. */
	public String getReleaseGroupId() {
		return releaseGroupId;
	}

	/** The provider installed when this prerequisite is missing. */
	public Package getChosen() {
		return chosen;
	}

	/**
	 * For messages and the description, e.g. "drake (drakebeta2021)", "ad_v1_70patch1 (or ad 1.71 or newer)"
	 * or "quoth (or quoth 2.1 or newer, quoth2pt2full)" when a newer package than the named one is installed.
	 */
	public String describe() {
		if (named == null) {
			return getId() + " (" + chosen.getId() + ")";
		}
		String orNewer = "or " + releaseGroupId + " " + versionOf(named) + " or newer";
		return chosen == named
			? getId() + " (" + orNewer + ")"
			: getId() + " (" + orNewer + ", " + chosen.getId() + ")";
	}

	@Override
	public boolean isInstalled() {
		boolean onlyPatches = providers.stream().allMatch(p -> p.getRelease().patch());
		for (Package p : providers) {
			if (!p.isInstalled()) {
				continue;
			}
			if (named == null) {
				if (onlyPatches || !p.getRelease().patch()) {
					return true;
				}
			} else if (p == named || p == chosen
				|| (!p.getRelease().patch() && PackageVersion.compare(versionOf(p), versionOf(named)) >= 0)) {
				return true;
			}
		}
		return false;
	}

	/** Ignored: only the providers tell whether it is installed. */
	@Override
	public void setInstalled(boolean installed) {}

	@Override
	public PackageFileList getFileList() {
		return new PackageFileList(getId());
	}

	@Override
	public void addChangeListener(ChangeListener l) {}

	@Override
	public void removeChangeListener(ChangeListener l) {}

	@Override
	protected void notifyChangeListeners() {}
}
