package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.Requirement;
import de.haukerehfeld.quakeinjector.model.UnavailableRequirement;

import java.util.ArrayList;
import java.util.List;

/**
 * Every prerequisite ({@code dependency=} or {@code depends=} tag) must be a package in the database or an official
 * expansion; the parsers make anything else an {@link UnavailableRequirement}, which can't be installed.
 */
final class PrerequisiteCheck {
	private PrerequisiteCheck() {
	}

	static List<DatabaseFinding> check(Package pkg) {
		List<DatabaseFinding> findings = new ArrayList<>();
		if (pkg.getRequirements() == null) {
			return findings;
		}
		for (Requirement r : pkg.getRequirements()) {
			if (r instanceof UnavailableRequirement) {
				findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.MISSING_PREREQUISITE,
					"prerequisite " + r.getId() + " is not in the package database"));
			}
		}
		return findings;
	}
}
