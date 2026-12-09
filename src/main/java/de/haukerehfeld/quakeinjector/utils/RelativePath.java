package de.haukerehfeld.quakeinjector.utils;

import java.io.File;
import java.nio.file.Path;
import java.util.Objects;

public class RelativePath {

	/**
	 * Get relative path of File 'f' with respect to 'home' directory.
	 * <pre>example:
	 * home = /a/b/c
	 * f    = /a/d/e/x.txt
	 * s    = getRelativePath(home,f) = ../../d/e/x.txt
	 * </pre>
	 * Both are made absolute (a relative one is taken from the working directory) and normalized first.
	 * If there is no relative path, the absolute path of {@code file} is returned: on Windows, for a file
	 * on another drive or share.
	 */
	public static File getRelativePath(File home, File file) {
		Path homePath = home.toPath().toAbsolutePath().normalize();
		Path filePath = file.toPath().toAbsolutePath().normalize();
		if (!Objects.equals(homePath.getRoot(), filePath.getRoot())) {
			return filePath.toFile();
		}
		return homePath.relativize(filePath).toFile();
	}

	/**
	 * The path of {@code file} relative to {@code home} if it is inside {@code home}, otherwise its absolute
	 * path: {@code /usr/games/quakespasm}, not {@code ../../../usr/games/quakespasm}.
	 */
	public static File relativeIfInside(File home, File file) {
		File relative = getRelativePath(home, file);
		if (relative.isAbsolute() || relative.toPath().startsWith("..")) {
			return file.toPath().toAbsolutePath().normalize().toFile();
		}
		return relative;
	}
}
