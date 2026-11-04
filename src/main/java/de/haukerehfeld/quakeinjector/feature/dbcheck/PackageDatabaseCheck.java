package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.Requirement;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds logical errors in the entries of the package database, working on the loaded package list.
 * <p>
 * Checks, each on one package (and its prerequisites): {@link MapLocationCheck},
 * {@link GameDirCheck}, {@link StartMapCheck}, {@link SafePathCheck}, {@link PrerequisiteCheck},
 * {@link MissingModTagCheck}, {@link UndeclaredModDependencyCheck} (which looks at the whole list for the mods' directories).
 */
public final class PackageDatabaseCheck {
	private PackageDatabaseCheck() {
	}

	/**
	 * @param requirements the loaded package list; entries that aren't packages are skipped
	 * @return the errors found, in the order of the list, for each package in the order of the checks above
	 */
	public static List<DatabaseFinding> check(Iterable<? extends Requirement> requirements) {
		List<DatabaseFinding> findings = new ArrayList<>();
		UndeclaredModDependencyCheck undeclaredModDependency = new UndeclaredModDependencyCheck(requirements);
		for (Requirement r : requirements) {
			if (r instanceof Package pkg) {
				findings.addAll(MapLocationCheck.check(pkg));
				findings.addAll(GameDirCheck.check(pkg));
				findings.addAll(StartMapCheck.check(pkg));
				findings.addAll(SafePathCheck.check(pkg));
				findings.addAll(PrerequisiteCheck.check(pkg));
				findings.addAll(MissingModTagCheck.check(pkg));
				findings.addAll(undeclaredModDependency.check(pkg));
			}
		}
		return findings;
	}
}
