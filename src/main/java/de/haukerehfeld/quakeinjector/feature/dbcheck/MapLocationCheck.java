package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.Package;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps ({@code .bsp} files) must end up in {@code <game dir>/maps/}, otherwise the engine can't
 * load them.
 * <p>
 * Goes by the package's file list from the database ({@link Package#getSupposedFileList}), which
 * holds the paths in the Quake directory after the extract mapping, the same ones the install
 * writes. {@code .bsp} files in a {@code progs} folder are models, not maps, and are skipped.
 */
final class MapLocationCheck {
	private MapLocationCheck() {
	}

	static List<DatabaseFinding> check(Package pkg) {
		List<DatabaseFinding> findings = new ArrayList<>();
		for (String path : PackageFiles.paths(pkg)) {
			if (PackageFiles.isMap(path) && !PackageFiles.isLoadableMap(path)) {
				findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.MAP_LOCATION,
					path + " is not in <game dir>/maps/ and cannot be loaded"));
			}
		}
		return findings;
	}
}
