package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.FileInfo;
import de.haukerehfeld.quakeinjector.model.MapPaths;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.PackageFileList;
import de.haukerehfeld.quakeinjector.model.PackageMaps;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reading the paths of a package's file list from the database ({@link Package#getSupposedFileList}):
 * paths in the Quake directory, after the extract mapping, separated by "/".
 */
final class PackageFiles {
	private PackageFiles() {
	}

	/** The paths of the package's files; empty without a file list. */
	static List<String> paths(Package pkg) {
		List<String> paths = new ArrayList<>();
		PackageFileList files = pkg.getSupposedFileList();
		if (files != null) {
			for (FileInfo file : files) {
				paths.add(file.getName());
			}
		}
		return paths;
	}

	/** The package and its prerequisites (a package, or the chosen provider of a release group), also theirs, each once. */
	static Set<Package> withPrerequisites(Package pkg) {
		return PackageMaps.withPrerequisites(pkg);
	}

	/** The folders the file is in, from the Quake directory down. */
	static List<String> folders(String path) {
		return MapPaths.folders(path);
	}

	/** The game directory the file is in, in lower case; null for a file directly in the Quake directory. */
	static String gameDir(String path) {
		List<String> folders = folders(path);
		return folders.isEmpty() ? null : folders.get(0).toLowerCase(Locale.ROOT);
	}

	/** A {@code .bsp} file that isn't a model in a {@code progs} folder. */
	static boolean isMap(String path) {
		return MapPaths.isMap(path);
	}

	/** A map in {@code <game dir>/maps/}, where the engine loads it from. */
	static boolean isLoadableMap(String path) {
		return MapPaths.isLoadableMap(path);
	}

	/** {@link MapPaths#mapName}: the name the engine loads a map by, in lower case; null if it isn't a loadable map. */
	static String mapName(String path) {
		return MapPaths.mapName(path);
	}

	static boolean isPak(String path) {
		return path.toLowerCase(Locale.ROOT).endsWith(".pak");
	}
}
