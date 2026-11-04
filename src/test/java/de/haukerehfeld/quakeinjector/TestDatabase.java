package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.feature.list.PackageDatabaseSolrJsonParser;
import de.haukerehfeld.quakeinjector.model.Configuration;
import de.haukerehfeld.quakeinjector.model.Requirement;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Package database entries for tests, built like the server sends them and run through the real
 * parser, so the extract mapping is applied and prerequisites are resolved as in the app.
 */
final class TestDatabase {

	private TestDatabase() {
	}

	/** The package list the real parser makes of the database {@code json} (see {@link Entry#database}). */
	static List<Requirement> parse(String json) {
		var parser = new PackageDatabaseSolrJsonParser(new Configuration(new File("nonexistent")));
		return parser.parse(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
	}

	/** One entry of the package database, as the server sends it; the id is the zip file's name. */
	static final class Entry {
		private final String id;
		private String extract;
		private final Map<String, String> extractMapping = new LinkedHashMap<>();
		private final List<String> tags = new ArrayList<>();
		private String[] files = {};
		private final Map<String, String[]> paks = new LinkedHashMap<>();
		private String sha256;
		private String url;

		Entry(String id) {
			this.id = id;
		}

		/** {@code install.extract}; without it the zip is extracted into the Quake directory. */
		Entry extract(String extract) {
			this.extract = extract;
			return this;
		}

		/** An {@code install.extractmapping} rule. */
		Entry map(String from, String to) {
			extractMapping.put(from, to);
			return this;
		}

		Entry commandline(String commandline) {
			tags.add("commandline=" + commandline);
			return this;
		}

		Entry startmaps(String... startmaps) {
			for (String s : startmaps) {
				tags.add("startmap=" + s);
			}
			return this;
		}

		Entry dependencies(String... ids) {
			for (String s : ids) {
				tags.add("dependency=" + s);
			}
			return this;
		}

		/** Any other tags, as written, e.g. {@code provides='drake=2.0'} or {@code patch=yes}. */
		Entry tags(String... tags) {
			this.tags.addAll(List.of(tags));
			return this;
		}

		/** The package's SHA-256; without it, the id followed by "sha". */
		Entry sha256(String sha256) {
			this.sha256 = sha256;
			return this;
		}

		/** The download address; without it, a web address that doesn't exist. */
		Entry url(String url) {
			this.url = url;
			return this;
		}

		/** An archive in the zip whose contents the database lists (nested under its {@code files}). */
		Entry pak(String path, String... contents) {
			paks.put(path, contents);
			return this;
		}

		/** The files in the zip. */
		Entry files(String... files) {
			this.files = files;
			return this;
		}

		static String database(Entry... entries) {
			StringBuilder json = new StringBuilder("[");
			for (Entry e : entries) {
				if (json.length() > 1) {
					json.append(',');
				}
				json.append(e.json());
			}
			return json.append(']').toString();
		}

		String json() {
			StringBuilder fileJson = new StringBuilder();
			for (String f : files) {
				if (fileJson.length() > 0) {
					fileJson.append(',');
				}
				fileJson.append(quote(f)).append(":{\"bytes\":10,\"sha256\":\"ab\",\"timestamp\":\"2001-01-01T00:00:00.000Z\"}");
			}
			for (Map.Entry<String, String[]> pak : paks.entrySet()) {
				if (fileJson.length() > 0) {
					fileJson.append(',');
				}
				StringBuilder inner = new StringBuilder();
				for (String f : pak.getValue()) {
					if (inner.length() > 0) {
						inner.append(',');
					}
					inner.append(quote(f)).append(":{\"bytes\":5,\"sha256\":\"cd\"}");
				}
				fileJson.append(quote(pak.getKey()))
					.append(":{\"bytes\":10,\"files\":{").append(inner)
					.append("},\"sha256\":\"ab\",\"timestamp\":\"2001-01-01T00:00:00.000Z\"}");
			}
			StringBuilder install = new StringBuilder();
			if (extract != null || !extractMapping.isEmpty()) {
				install.append("\"install\":{");
				if (extract != null) {
					install.append("\"extract\":").append(quote(extract));
				}
				if (!extractMapping.isEmpty()) {
					if (extract != null) {
						install.append(',');
					}
					install.append("\"extractmapping\":{");
					boolean first = true;
					for (Map.Entry<String, String> m : extractMapping.entrySet()) {
						if (!first) {
							install.append(',');
						}
						first = false;
						install.append(quote(m.getKey())).append(':').append(quote(m.getValue()));
					}
					install.append('}');
				}
				install.append("},");
			}
			StringBuilder tagJson = new StringBuilder();
			for (String t : tags) {
				tagJson.append(',').append(quote(t));
			}
			return "{\"bytes\":100,\"description\":\"A map.\","
				+ "\"files\":{" + fileJson + "},"
				+ install
				+ "\"sha256\":" + quote(sha256 != null ? sha256 : id + "sha") + ","
				+ "\"tags\":[\"author=someone\",\"filename=" + id + ".zip\",\"release_date=2001-01-01\",\"title=" + id + "\","
				+ "\"type=map\"" + tagJson + "],"
				+ "\"urls\":[" + quote(url != null ? url : "https://example.com/" + id + ".zip") + "]}";
		}

		private static String quote(String s) {
			return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
		}
	}
}
