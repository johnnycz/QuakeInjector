package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.EngineGameDirs;
import de.haukerehfeld.quakeinjector.model.Mod;
import de.haukerehfeld.quakeinjector.model.OfficialExpansion;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.ReleaseGroupRequirement;
import de.haukerehfeld.quakeinjector.model.Requirement;

import java.util.ArrayList;
import java.util.List;

/**
 * A package built on a well-known mod should say so in its {@code mod=} tag: reported when it has none,
 * but a prerequisite is the mod (a release group like {@code quoth}, a package providing it like
 * {@code copper_v1_30}, or one named like it, {@code nehahra}) or its command line loads the mod's game
 * directory ({@code -game ad}, {@code -nehahra}, also {@code alk1.2} for Alkaline). Not reported:
 * official expansions (the database doesn't tag them), and
 * a mod's own packages, which provide it ({@code copper_v1_30} is Copper, not built on it).
 */
final class MissingModTagCheck {
	private MissingModTagCheck() {
	}

	static List<DatabaseFinding> check(Package pkg) {
		List<DatabaseFinding> findings = new ArrayList<>();
		if (pkg.getModTag() != null && !pkg.getModTag().isBlank()) {
			return findings;
		}
		String reason = null;
		Mod mod = null;
		if (pkg.getRequirements() != null) {
			for (Requirement r : pkg.getRequirements()) {
				mod = reportable(pkg, prerequisiteName(r));
				if (mod != null) {
					reason = "prerequisite " + r.getId();
					break;
				}
			}
		}
		if (mod == null) {
			List<String> dirs = new ArrayList<>(EngineGameDirs.requested(pkg.getCommandline()));
			for (int i = dirs.size() - 1; i >= 0 && mod == null; i--) {
				mod = reportable(pkg, dirs.get(i));
				if (mod != null) {
					reason = "command line loads " + dirs.get(i) + "/";
				}
			}
		}
		if (mod != null) {
			findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.MISSING_MOD_TAG,
				"no mod= tag, but built on " + mod.fullName() + " (" + reason + ")"));
		}
		return findings;
	}

	/** The well-known mod {@code name} stands for, if it should be in the tag; null otherwise. */
	private static Mod reportable(Package pkg, String name) {
		Mod mod = Mod.of(name);
		if (mod == null || !mod.isWellKnown() || OfficialExpansion.forId(mod.id()).isPresent()) {
			return null;
		}
		for (var provides : pkg.getRelease().provides()) {
			if (mod.equals(Mod.of(provides.releaseGroupId()))) {
				return null;
			}
		}
		return mod;
	}

	/**
	 * The name a prerequisite stands for: a release group, the release group of a prerequisite package, or the
	 * filenameId of one in no release group ({@code nehahra}).
	 */
	private static String prerequisiteName(Requirement r) {
		if (r instanceof ReleaseGroupRequirement group) {
			return group.getReleaseGroupId();
		}
		if (r instanceof Package p) {
			return p.getRelease().provides().isEmpty() ? p.getId() : p.getRelease().provides().get(0).releaseGroupId();
		}
		return null;
	}
}
