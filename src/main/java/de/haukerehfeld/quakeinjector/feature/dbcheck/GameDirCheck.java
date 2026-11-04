package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.EngineGameDirs;
import de.haukerehfeld.quakeinjector.model.OfficialExpansion;
import de.haukerehfeld.quakeinjector.model.Package;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The command line must load the game directories the maps are in, and only ask for directories
 * that are there.
 * <ul>
 * <li>Maps in {@code <dir>/maps/} with {@code <dir>} not loaded by the command line
 *     ({@link EngineGameDirs#loaded}) can't be started; one finding per directory.
 * <li>A directory the command line asks for that neither the package nor its prerequisites put files
 *     in makes the engine fail or fall back to {@code id1}. Official expansions are skipped: the user
 *     owns them, the database can't install them.
 * </ul>
 */
final class GameDirCheck {
	private GameDirCheck() {
	}

	static List<DatabaseFinding> check(Package pkg) {
		List<DatabaseFinding> findings = new ArrayList<>();
		String commandLine = pkg.getCommandline();
		boolean noCommandLine = commandLine == null || commandLine.isBlank();
		String shown = noCommandLine ? "" : "the command line \"" + commandLine.trim() + "\"";

		Set<String> loaded = EngineGameDirs.loaded(commandLine);
		Map<String, Integer> mapsNotLoaded = new LinkedHashMap<>();
		for (String path : PackageFiles.paths(pkg)) {
			if (PackageFiles.isLoadableMap(path)) {
				String dir = PackageFiles.gameDir(path);
				if (!loaded.contains(dir)) {
					mapsNotLoaded.merge(dir, 1, Integer::sum);
				}
			}
		}
		for (Map.Entry<String, Integer> e : mapsNotLoaded.entrySet()) {
			String dir = e.getKey();
			findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.GAME_DIR,
				e.getValue() + (e.getValue() == 1 ? " map" : " maps") + " in " + dir + "/maps/, but "
					+ (noCommandLine ? "there is no command line" : shown + " doesn't load " + dir + "/")
					+ " (needs -game " + dir + ")"));
		}

		Set<String> provided = new HashSet<>();
		for (Package p : PackageFiles.withPrerequisites(pkg)) {
			for (String path : PackageFiles.paths(p)) {
				String dir = PackageFiles.gameDir(path);
				if (dir != null) {
					provided.add(dir);
				}
			}
		}
		for (String dir : EngineGameDirs.requested(commandLine)) {
			if (!provided.contains(dir) && OfficialExpansion.forId(dir).isEmpty()) {
				findings.add(new DatabaseFinding(pkg.getId(), DatabaseFinding.Kind.GAME_DIR,
					shown + " loads " + dir + "/, but neither the package nor its prerequisites put files there"));
			}
		}
		return findings;
	}
}
