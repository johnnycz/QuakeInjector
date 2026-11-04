package de.haukerehfeld.quakeinjector.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which files of a package are maps, by their paths in the Quake directory (after the extract
 * mapping, separated by "/").
 */
public final class MapPaths {
	private MapPaths() {
	}

	/** The folders the file is in, from the Quake directory down. */
	public static List<String> folders(String path) {
		List<String> folders = new ArrayList<>();
		String[] parts = path.split("/");
		for (int i = 0; i < parts.length - 1; i++) {
			if (!parts[i].isEmpty()) {
				folders.add(parts[i]);
			}
		}
		return folders;
	}

	/** A {@code .bsp} file that isn't a model in a {@code progs} folder. */
	public static boolean isMap(String path) {
		if (!path.toLowerCase(Locale.ROOT).endsWith(".bsp")) {
			return false;
		}
		for (String folder : folders(path)) {
			if (folder.equalsIgnoreCase("progs")) {
				return false;
			}
		}
		return true;
	}

	/** A map in {@code <game dir>/maps/}, where the engine loads it from. */
	public static boolean isLoadableMap(String path) {
		List<String> folders = folders(path);
		return isMap(path) && folders.size() >= 2 && folders.get(1).equalsIgnoreCase("maps");
	}

	/**
	 * The name the engine loads a map by ({@code map <name>}): the path below {@code <game dir>/maps/}
	 * without {@code .bsp}, in lower case; null if it isn't a loadable map.
	 */
	public static String mapName(String path) {
		if (!isLoadableMap(path)) {
			return null;
		}
		return belowMaps(path).toLowerCase(Locale.ROOT);
	}

	/**
	 * The name of a map a player would start: {@code <game dir>/maps/<name>.bsp} directly in
	 * {@code maps/}, without {@code .bsp}, in the file's case; null for anything else, also for the
	 * brush models Quake keeps in {@code maps/} ({@code b_*.bsp}, e.g. ammo boxes).
	 */
	public static String playableMapName(String path) {
		if (!isLoadableMap(path) || folders(path).size() != 2) {
			return null;
		}
		String name = belowMaps(path);
		return name.toLowerCase(Locale.ROOT).startsWith("b_") ? null : name;
	}

	private static String belowMaps(String path) {
		List<String> parts = new ArrayList<>();
		for (String part : path.split("/")) {
			if (!part.isEmpty()) {
				parts.add(part);
			}
		}
		String belowMaps = String.join("/", parts.subList(2, parts.size()));
		return belowMaps.substring(0, belowMaps.length() - ".bsp".length());
	}
}
