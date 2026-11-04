package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.PackageMaps;
import de.haukerehfeld.quakeinjector.model.StartMapSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Start maps Play can't use as the database names them.
 * <p>
 * A {@code startmap=} tag needs a map file, {@code <game dir>/maps/<start map>.bsp}, in the package or
 * its prerequisites, loose or in an archive the database lists ({@link PackageMaps#checkTags}); the
 * parser drops a tag without one and uses one ending in {@code .bsp} without it, and the message says
 * so. Not reported where the map can come from somewhere the database doesn't show (an archive whose
 * contents it doesn't list, Quake's own maps, the official expansions).
 * <p>
 * Without a usable tag the parser picks the start maps from the package's maps ({@link StartMapSource});
 * that is reported when all tags were dropped, and when there are several maps, none with "start" in its
 * name or named after the package ({@link StartMapSource#ALL_MAPS}), so nothing tells which one to start.
 */
final class StartMapCheck {
	/** A tag differing from a map name in at most this many letters gets that map as a hint. */
	private static final int HINT_DISTANCE = 2;

	private StartMapCheck() {
	}

	static List<DatabaseFinding> check(Package pkg) {
		List<DatabaseFinding> findings = new ArrayList<>();
		List<PackageMaps.Tag> tags = PackageMaps.checkTags(pkg);
		Set<String> maps = null;
		for (PackageMaps.Tag tag : tags) {
			if (tag.status() == PackageMaps.Status.BSP_SUFFIX) {
				add(findings, pkg, "start map " + tag.tag() + " ends in .bsp, used as " + tag.usedAs());
			} else if (tag.status() == PackageMaps.Status.MISSING) {
				if (maps == null) {
					maps = PackageMaps.mapNames(pkg);
				}
				String closest = closest(tag.tag().toLowerCase(Locale.ROOT), maps);
				add(findings, pkg, "start map " + tag.tag() + " has no maps/" + tag.tag()
					+ ".bsp in the package or its prerequisites, dropped" + (closest != null ? " (closest map: " + closest + ")" : ""));
			}
		}
		boolean allDropped = !tags.isEmpty() && pkg.getStartMapSource() != StartMapSource.TAG;
		List<String> startmaps = pkg.getStartmaps() != null ? pkg.getStartmaps() : List.of();
		if (pkg.getStartMapSource() == StartMapSource.ALL_MAPS) {
			add(findings, pkg, (allDropped ? "all startmap= tags dropped and " : "no startmap= tag and ")
				+ startmaps.size() + " maps to choose from, none with \"start\" in its name or named after the package: "
				+ String.join(", ", startmaps));
		} else if (allDropped && pkg.getStartMapSource() == StartMapSource.NO_MAPS) {
			add(findings, pkg, "all startmap= tags dropped and the package has no maps, start map is the package id: "
				+ String.join(", ", startmaps));
		} else if (allDropped) {
			add(findings, pkg, "all startmap= tags dropped, start map from the package's maps: " + String.join(", ", startmaps));
		}
		return findings;
	}

	private static void add(List<DatabaseFinding> findings, Package pkg, String message) {
		findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.START_MAP, message));
	}

	/** The only map within {@link #HINT_DISTANCE} edits of the name; null if there is none or more than one. */
	static String closest(String name, Set<String> maps) {
		String found = null;
		for (String map : maps) {
			if (Math.abs(map.length() - name.length()) <= HINT_DISTANCE && distance(name, map) <= HINT_DISTANCE) {
				if (found != null) {
					return null;
				}
				found = map;
			}
		}
		return found;
	}

	/** Levenshtein distance: insertions, deletions and replacements. */
	private static int distance(String a, String b) {
		int[] previous = new int[b.length() + 1];
		int[] current = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) {
			previous[j] = j;
		}
		for (int i = 1; i <= a.length(); i++) {
			current[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int replace = previous[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
				current[j] = Math.min(replace, Math.min(previous[j], current[j - 1]) + 1);
			}
			int[] swap = previous;
			previous = current;
			current = swap;
		}
		return previous[b.length()];
	}
}
