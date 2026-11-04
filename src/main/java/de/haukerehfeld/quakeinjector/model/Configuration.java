/*
Copyright 2009 Hauke Rehfeld


This file is part of QuakeInjector.

QuakeInjector is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

QuakeInjector is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with QuakeInjector.  If not, see <http://www.gnu.org/licenses/>.
*/
package de.haukerehfeld.quakeinjector.model;

import de.haukerehfeld.quakeinjector.utils.BuildCommit;
import de.haukerehfeld.quakeinjector.utils.RelativePath;
import de.haukerehfeld.quakeinjector.utils.SafePath;
import de.haukerehfeld.quakeinjector.utils.UnsafePathException;
import de.haukerehfeld.quakeinjector.utils.Utils;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

import java.util.Map;
import java.util.HashMap;

import java.lang.reflect.Field;

/**
 * Handle the config/properties file and allow access to properties
 */
public class Configuration {
	private static final String CONFIGHEADER = "Quake Injector " + BuildCommit.getBuildCommit() + " config file";
	public static class EnginePath extends FileValue {
		private EnginePath() { super("enginePath", null); }
		
		/**
		 * @return where the zip entry gets extracted to, or null if the extract mapping skips it
		 * @throws UnsafePathException if it would end up outside the Quake directory
		 */
		public File getUnzipFile(Package map, String entryName) throws UnsafePathException {
			String relativePath = map.getExtractMapping().remap(entryName);
			if (relativePath == null) {
				return null;
			}
			return SafePath.resolve(get(), relativePath);
		}
	}
	public final EnginePath EnginePath = new EnginePath();

	/**
	 * Stored relative to the engine path when possible, so the Quake directory can move.
	 */
	public static class EngineExecutable extends FileValue {
		private EngineExecutable() { super("engineExecutable", new File("")); }

		/**
		 * Store {@code executable} relative to {@code enginePath}. Keeps it absolute if no relative
		 * path exists (e.g. another drive on Windows) or the engine path isn't set.
		 */
		public void setRelativeTo(File enginePath, File executable) {
			if (enginePath == null || executable == null || !executable.isAbsolute()) {
				set(executable);
				return;
			}
			try {
				set(RelativePath.getRelativePath(enginePath.getAbsoluteFile(), executable));
			}
			catch (IllegalArgumentException differentRoot) {
				set(executable);
			}
		}

		/** The executable as a full path: a relative one is resolved against {@code enginePath}. */
		public File resolveAgainst(File enginePath) {
			File executable = get();
			if (executable.isAbsolute() || enginePath == null) {
				return executable;
			}
			return new File(enginePath, executable.getPath());
		}
	}
	public final EngineExecutable EngineExecutable = new EngineExecutable();

	public static class WorkingDirAtExecutable extends BooleanValue {
		private WorkingDirAtExecutable() { super("workingDirAtExecutable", false); }
	}
	public final WorkingDirAtExecutable WorkingDirAtExecutable = new WorkingDirAtExecutable();

	public static class LocalDatabaseFile extends FileValue {
		private LocalDatabaseFile() { super("localDatabaseFile", new File("database.json")); }
	}
	public final LocalDatabaseFile LocalDatabaseFile = new LocalDatabaseFile();
	
	public class DownloadPath extends FileValue {
		private DownloadPath() { super("downloadPath", null); }
		public File get() {
			File result = super.get();
			if (result == null) {
				System.out.println("downloadpath null, returning default");
				return defaultPath();
			}
			return result;
		}

		private File defaultPath() {
			if (EnginePath.get() == null) {
				return null;
			}
			return new File(EnginePath.get() + File.separator + "downloads");
		}

		public void set(File v) {
			System.out.println("Setting downloadpath: " + v);
			if (v.equals(defaultPath()) || v.equals(new File(""))) {
				System.out.println(getClass() + " Setting downloadpath to null");
				super.set(null);
				return;
			}
			super.set(v);
		}
	}
	public final DownloadPath DownloadPath = new DownloadPath();

	public static class EngineCommandLine extends StringValue {
		private EngineCommandLine() { super("engineCommandline", ""); }
	}
	public final EngineCommandLine EngineCommandLine = new EngineCommandLine();

	public static class RepositoryDatabasePath extends StringValue {
		private RepositoryDatabasePath() { super("repositoryDatabase",
				"https://www.quaddicted.com/api/v1/?q=+tags:\"game_mode=singleplayer\" +tags:\"game=quake\""); }
	}
	public final RepositoryDatabasePath RepositoryDatabasePath = new RepositoryDatabasePath();
	
	public static class ScreenshotRepositoryPath extends StringValue {
		private ScreenshotRepositoryPath() { super("screenshotRepositoryPath",
				// https://www.quaddicted.com/files/quaddicted-images/by-sha256/a2/a25043c2b6c1c73b24e4a00c63d95a8a9e08943d8b8e39d7c4571ae3a1899d99/colony3.jpg
				"https://www.quaddicted.com/files/quaddicted-images/by-sha256/"); }
	}
	public final ScreenshotRepositoryPath ScreenshotRepositoryPath = new ScreenshotRepositoryPath();

	public static class MainWindowPositionX extends IntegerValue {
		private MainWindowPositionX() { super("mainWindowPositionX", null); }
	}
	public final MainWindowPositionX MainWindowPositionX = new MainWindowPositionX();

	public static class MainWindowPositionY extends IntegerValue {
		private MainWindowPositionY() { super("mainWindowPositionY", null); }
	}
	public final MainWindowPositionY MainWindowPositionY = new MainWindowPositionY();

	public static class MainWindowWidth extends IntegerValue {
		private MainWindowWidth() { super("mainWindowWidth", null); }
	}
	public final MainWindowWidth MainWindowWidth = new MainWindowWidth();

	public class MainWindowHeight extends IntegerValue {
		private MainWindowHeight() { super("mainWindowHeight", null); }
	}
	public final MainWindowHeight MainWindowHeight = new MainWindowHeight();

	public class MainWindowState extends IntegerValue {
		private MainWindowState() { super("mainWindowState", null); }
	}
	public final MainWindowState MainWindowState = new MainWindowState();

	/** The id of the package selected when the app was closed */
	public static class SelectedPackage extends StringValue {
		private SelectedPackage() { super("selectedPackage", null); }
	}
	public final SelectedPackage SelectedPackage = new SelectedPackage();

	/** The ids of the recently installed or played packages, newest first ({@link de.haukerehfeld.quakeinjector.model.RecentPackages#toSetting}) */
	public static class RecentPackagesSetting extends StringValue {
		private RecentPackagesSetting() { super("recentPackages", null); }
	}
	public final RecentPackagesSetting RecentPackages = new RecentPackagesSetting();

	public static class RepositoryBasePath extends StringValue {
		private final static String onlineRepositoryExtension = ".zip";
		
		private RepositoryBasePath() { super("repositoryBase", "https://www.quaddicted.com/files/by-sha256/"); }

		/**
		 * Get a complete Url to a map archive file in the repo
		 */
		public String getRepositoryUrl(String filename, String sha256) {
			return get() + sha256.substring(0, 2) + "/" + sha256 + "/" + filename;
		}
	}
	public final RepositoryBasePath RepositoryBasePath = new RepositoryBasePath();

	public static class MapWebpageBaseUrl extends StringValue {
		private MapWebpageBaseUrl() { super("mapWebpageBaseUrl", "https://www.quaddicted.com/db/v1/maps/"); }
	}
	public final MapWebpageBaseUrl mapWebpageBaseUrl = new MapWebpageBaseUrl();

	public static class UIThemeConfiguration extends StringValue {
		private UIThemeConfiguration() {
			super("uiTheme", null);
		}
	}
	public final UIThemeConfiguration uiTheme = new UIThemeConfiguration();

	/** Not 0: check the package database for logical errors at startup, once it was loaded (no settings dialog field) */
	public static class DatabaseCheck extends IntegerValue {
		private DatabaseCheck() { super("databaseCheck", 0); }

		public boolean isOn() {
			Integer v = get();
			return v != null && v != 0;
		}
	}
	public final DatabaseCheck DatabaseCheck = new DatabaseCheck();

	public final Map<String,Value<?>> All = new HashMap<String,Value<?>>();
	
	private File configFile;

	public Configuration(File configFile) {
		this.configFile = configFile;
		
//		//assign all fields to all list;
		Field[] fields = getClass().getDeclaredFields();
		for (Field f: fields) {
			//System.out.println(f.getType());
			//only value fields
			if (Value.class.isAssignableFrom(f.getType())) {
				try {
					All.put(f.getName(), (Value) f.get(this));
				}
				catch (java.lang.IllegalAccessException e) {
					e.printStackTrace();
				}
			}
		}

		init();
	}

	@SuppressWarnings("unchecked")
	private void set(Configuration c) {
		for (Map.Entry<String,Value<?>> e: c.All.entrySet()) {
			String key = e.getKey();
			Value<?> v = e.getValue();

			if (!v.equals(getValue(key))) {
				getValue(key).set(v.get());
			}
		}
	}

	private Value getValue(String key) {
		return All.get(key);
	}


	/**
	 * Make sure config is loaded
	 */
	public void init() {
		read();
	}

	/**
	 * Read the properties file or get default properties
	 */
	private void read() {
		System.out.println("Reading configuration...");
		Properties properties = new Properties(defaults());
		//config exists
		if (configFile.canRead()) {
			try {
				FileInputStream in = new FileInputStream(configFile);
				properties.load(in);
				in.close();
			}
			catch (java.io.FileNotFoundException e) {
				//this should never happen cause we just checked if we
				//can read -- but maybe another process fucks up...
				System.out.println("Can't read config file (" + e.getMessage() + ") even though i just checked if i can "
								   + "read it. Using defaults...");

			}
			catch (java.io.IOException e) {
				// if we can't read the config file, just use the defaults
				System.out.println("Couldn't read config file: " + e.getMessage() + ". Using defaults...");
			}
		}

		set(properties);
	}

	@SuppressWarnings("unchecked")
	public void set(Properties p) {
		for (String key: All.keySet()) {
			String s = p.getProperty(key);
			if (s == null) {
				continue;
			}
			
			Value v = All.get(key);
			v.set(v.stringToValue(s));
			//System.out.println("Setting " + key + ": " + p.getProperty(key));
		}
	}

	public void get(Properties p) {
		for (String key: All.keySet()) {
			Value v = All.get(key);
			if (v.exists()) {
				//System.out.println("Writing " + key + " to " + v.toString() + " from " + v.getClass() + ": " + v);
				p.setProperty(key, v.toString());
			}
			else {
				if (p.getProperty(key) != null) {
					p.remove(key);
				}
			}
		}
	}
	

	/**
	 * Write the settings to the config file.
	 * @throws java.io.IOException if its directory isn't writable or writing fails
	 */
	public void write() throws java.io.IOException {
		if (!Utils.canWriteToDirectory(configFile.getAbsoluteFile().getParentFile())) {
			System.out.println("Cannot write to config directory!");
			throw new java.io.FileNotFoundException("Cannot write to config directory");
		}
		System.out.print("Writing configuration...");

		Properties properties = new Properties(defaults());
		get(properties);
		try (FileOutputStream out = new FileOutputStream(configFile)) {
			properties.store(out, CONFIGHEADER);
		}
		System.out.println("done.");
	}

	/**
	 * {@link #write}, and if that fails, try to make the config directory writable and write again
	 * (Windows Vista/7 can make the program directory read-only).
	 * @throws java.io.IOException if the second try fails as well
	 */
	public void writeOrMakeWritable() throws java.io.IOException {
		try {
			write();
			return;
		}
		catch (java.io.IOException e) {
			System.err.println("Can't write config file: " + e.getMessage());
		}
		File dir = configFile.getAbsoluteFile().getParentFile();
		System.out.println("Trying to set directory (" + dir + ") writable..");
		try {
			dir.setWritable(true);
		}
		catch (SecurityException securityError) {
			System.out.println("Couldn't set writable: " + securityError);
		}
		write();
	}

	/**
	 * Get Default properties
	 */
	private Properties defaults() {
		Properties defaults = new Properties();

		//System.out.println("Setting defaults: ");

		for (String key: All.keySet()) {
			Value<?> v = All.get(key);
			Object value = v.defaultValue();
			//System.out.println("Setting defaults: " + v.key() + ", " + v.defaultValue());
			if (value == null) {
				continue;
			}
			defaults.setProperty(v.key(), v.toString());
		}
		return defaults;
	}

	public interface Value<T> {
		public T get();
		public void set(T v);
		public String key();
		public T defaultValue();
		public T stringToValue(String s);

		/**
		 * @return true if this has a value different from the default one
		 */
		public boolean exists();
		
		/**
		 * @return true if exists() or has a defaultvalue
		 */
		public boolean existsOrDefault();
	}

	public abstract static class AbstractValue<T> implements Value<T> {
		private String key;
		private T defaultValue;
		private T value;

		protected AbstractValue(String key, T defaultValue) {
			this.key = key;
			this.defaultValue = defaultValue;
		}

		public abstract T stringToValue(String v);

		public String key() {
			return key;
		}

		public T defaultValue() {
			return defaultValue;
		}

		public boolean existsOrDefault() {
			return exists() || defaultValue != null;
		}

		public T get() {
			if (value == null) {
				return defaultValue;
			}
			return value;
		}

		public void set(T v) {
			if (v == null || v.equals(defaultValue())) {
				//System.out.println(getClass() + ": Setting to null or default");
				value = null;
				return;
			}
			value = v;
		}

		public boolean exists() {
			return value != null;
		}

		public String toString() {
			return existsOrDefault() ? get().toString() : null;
		}
	}

	public abstract static class StringValue extends AbstractValue<String> {
		protected StringValue(String key, String defaultValue) { super(key, defaultValue); }
		
		public String stringToValue(String v) {
			return v;
		}

		public String toString() {
			return get();
		}
	}

	public abstract static class FileValue extends AbstractValue<File> {
		protected FileValue(String key, File defaultValue) { super(key, defaultValue); }
		
		public File stringToValue(String v) {
			return new File(v);
		}
	}
	

	public abstract static class BooleanValue extends AbstractValue<Boolean> {
		protected BooleanValue(String key, boolean defaultValue) { super(key, defaultValue); }
		
		public Boolean stringToValue(String v) {
			return Boolean.valueOf(v);
		}
	}

	public abstract static class IntegerValue extends AbstractValue<Integer> {
		protected IntegerValue(String key, Integer defaultValue) { super(key, defaultValue); }
		
		public Integer stringToValue(String v) {
			if (v == null) {
				return null;
			}
			try {
				return Integer.valueOf(v);
			}
			catch (java.lang.NumberFormatException e) {
				System.err.println(e);
				e.printStackTrace();

				return null;
			}
		}
	}
	

}
