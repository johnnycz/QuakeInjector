package de.haukerehfeld.quakeinjector.model;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The game directories an engine loads with a package's command line: always {@code id1}, plus
 * {@code -game <dir>} and the switches {@code -hipnotic}, {@code -rogue}, {@code -quoth} and
 * {@code -nehahra}, which load the directory of that name (they can be combined with {@code -game}).
 */
public final class EngineGameDirs {
	public static final String ID1 = "id1";

	private EngineGameDirs() {
	}

	/** The directories the command line asks for, in lower case, without {@code id1}. */
	public static Set<String> requested(String commandLine) {
		Set<String> dirs = new LinkedHashSet<>();
		if (commandLine == null) {
			return dirs;
		}
		String[] args = commandLine.trim().split("\\s+");
		for (int i = 0; i < args.length; i++) {
			String arg = args[i].toLowerCase(Locale.ROOT);
			switch (arg) {
				case "-game" -> {
					if (i + 1 < args.length) {
						dirs.add(args[++i].toLowerCase(Locale.ROOT));
					}
				}
				case "-hipnotic", "-rogue", "-quoth", "-nehahra" -> dirs.add(arg.substring(1));
				default -> { }
			}
		}
		dirs.remove(ID1);
		return dirs;
	}

	/** The directories the engine loads maps from with this command line, in lower case. */
	public static Set<String> loaded(String commandLine) {
		Set<String> dirs = new LinkedHashSet<>();
		dirs.add(ID1);
		dirs.addAll(requested(commandLine));
		return dirs;
	}
}
