package de.haukerehfeld.quakeinjector.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The files inside a package's archives ({@code .pak} files), as the database lists them, by the
 * archive's path in the Quake directory (after the extract mapping).
 * <p>
 * The engine sees an archive's files as if they were in the archive's folder, so each path here is
 * placed there: {@code maps/start.bsp} in {@code ad/pak1.pak} is {@code ad/maps/start.bsp}. These
 * files are never on disk by themselves, so they are kept apart from the package's file list.
 * An archive the database doesn't list is missing here: its contents are unknown.
 */
public final class PakContents {
	public static final PakContents NONE = new PakContents(Map.of());

	private final Map<String, List<String>> contents;

	/** @param contents for each archive's path, the paths of its files placed in the archive's folder */
	public PakContents(Map<String, List<String>> contents) {
		Map<String, List<String>> copy = new LinkedHashMap<>();
		contents.forEach((pak, paths) -> copy.put(pak, List.copyOf(paths)));
		this.contents = Collections.unmodifiableMap(copy);
	}

	/** Whether the database lists the contents of the archive at this path. */
	public boolean isListed(String pakPath) {
		return contents.containsKey(pakPath);
	}

	/** The paths of the files in all listed archives, placed in each archive's folder. */
	public List<String> paths() {
		List<String> paths = new ArrayList<>();
		contents.values().forEach(paths::addAll);
		return paths;
	}

	/** The paths of the files in one archive, placed in its folder; empty if it isn't listed. */
	public List<String> paths(String pakPath) {
		return contents.getOrDefault(pakPath, List.of());
	}
}
