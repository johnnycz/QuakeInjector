package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.utils.SafePath;
import de.haukerehfeld.quakeinjector.utils.UnsafePathException;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Every file must stay inside the Quake directory ({@link SafePath}); one that doesn't makes the
 * whole install fail before anything is written.
 */
final class SafePathCheck {
	/** Any directory will do: {@link SafePath} only compares paths, it doesn't touch the disk. */
	private static final File QUAKE_DIRECTORY = new File("quake");

	private SafePathCheck() {
	}

	static List<DatabaseFinding> check(Package pkg) {
		List<DatabaseFinding> findings = new ArrayList<>();
		for (String path : PackageFiles.paths(pkg)) {
			try {
				SafePath.resolve(QUAKE_DIRECTORY, path);
			} catch (UnsafePathException e) {
				findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.UNSAFE_PATH,
					path + " leads outside the Quake directory, installing fails"));
			}
		}
		return findings;
	}
}
