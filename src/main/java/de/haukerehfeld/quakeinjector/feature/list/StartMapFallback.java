package de.haukerehfeld.quakeinjector.feature.list;

import de.haukerehfeld.quakeinjector.model.MapPaths;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.PackageMaps;
import de.haukerehfeld.quakeinjector.model.StartMapSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Picks a package's start maps, once its prerequisites are resolved: its {@code startmap=} tags whose
 * map is there or can't be checked ({@link PackageMaps#checkTags}; a tag ending in {@code .bsp} without
 * it). Without such a tag, from the package's own maps ({@link MapPaths#playableMapName}, loose and in
 * listed archives), by the rules of {@link StartMapSource}.
 */
final class StartMapFallback {
	/** The start maps, in the order of the drop-down, and where they come from. */
	record Result(List<String> startmaps, StartMapSource source) {
	}

	private StartMapFallback() {
	}

	static Result choose(Package pkg) {
		List<String> kept = new ArrayList<>();
		for (PackageMaps.Tag tag : PackageMaps.checkTags(pkg)) {
			if (tag.usedAs() != null && kept.stream().noneMatch(tag.usedAs()::equalsIgnoreCase)) {
				kept.add(tag.usedAs());
			}
		}
		if (!kept.isEmpty()) {
			return new Result(startFirst(kept), StartMapSource.TAG);
		}
		return fromMaps(pkg.getId(), PackageMaps.ownPaths(pkg));
	}

	/**
	 * @param packageId the package id (the zip file's name without extension)
	 * @param paths the package's files in the Quake directory, loose and placed out of its archives
	 */
	static Result fromMaps(String packageId, Iterable<String> paths) {
		Map<String, String> byLowerName = new LinkedHashMap<>();
		for (String path : paths) {
			String name = MapPaths.playableMapName(path);
			if (name != null) {
				byLowerName.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
			}
		}
		List<String> maps = new ArrayList<>(byLowerName.values());
		maps.sort(Comparator.comparing((String m) -> m.toLowerCase(Locale.ROOT)).thenComparing(m -> m));

		if (maps.isEmpty()) {
			return new Result(new ArrayList<>(List.of(packageId)), StartMapSource.NO_MAPS);
		}
		if (maps.size() == 1) {
			return new Result(maps, StartMapSource.SINGLE_MAP);
		}
		List<String> startNamed = new ArrayList<>();
		for (String map : maps) {
			if (map.toLowerCase(Locale.ROOT).contains("start")) {
				startNamed.add(map);
			}
		}
		if (!startNamed.isEmpty()) {
			// an exact "start" first, the others keep their order
			startNamed.sort(Comparator.comparing(m -> !m.equalsIgnoreCase("start")));
			return new Result(startNamed, StartMapSource.START_NAMED);
		}
		String named = byLowerName.get(packageId.toLowerCase(Locale.ROOT));
		if (named != null) {
			return new Result(new ArrayList<>(List.of(named)), StartMapSource.PACKAGE_ID);
		}
		return new Result(maps, StartMapSource.ALL_MAPS);
	}

	/** Tagged maps with "start" in their name first, otherwise in the order of the tags. */
	private static List<String> startFirst(List<String> startMaps) {
		List<String> result = new ArrayList<>(startMaps.size());
		List<String> others = new ArrayList<>(startMaps.size());
		for (String map : startMaps) {
			if (map.contains("start")) {
				result.add(map);
			} else {
				others.add(map);
			}
		}
		result.addAll(others);
		return result;
	}
}
