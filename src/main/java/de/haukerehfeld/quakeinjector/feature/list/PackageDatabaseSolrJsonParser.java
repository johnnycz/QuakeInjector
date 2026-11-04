/*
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
package de.haukerehfeld.quakeinjector.feature.list;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import de.haukerehfeld.quakeinjector.model.Configuration;
import de.haukerehfeld.quakeinjector.model.*;
import de.haukerehfeld.quakeinjector.model.Package;

import java.io.IOException;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Parses the output of <a href="https://www.quaddicted.com/api/v1/">https://www.quaddicted.com/api/v1/</a>
 * which is a slightly updated API for Quaddicted website, superseding the previous "jsons". It is
 * also commonly referred to as Solr
 */
public class PackageDatabaseSolrJsonParser implements PackageDatabaseParser {

    private final SimpleDateFormat dateParser = new SimpleDateFormat("yyyy-MM-dd");
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final Configuration configuration;

    public PackageDatabaseSolrJsonParser(Configuration configuration) {
        this.configuration = configuration;
    }

    private static class JsonPackage {
        public String sha256;
        public List<String> tags;
        public List<String> urls;
        public long bytes;
        public List<String> notes;
        public Install install;
        public String description;
		public Map<String, JsonPackageFile> files;
    }

	private static class JsonPackageFile {
		public long bytes;
		public String sha256;
		public String timestamp;
		/** The files inside an archive ({@code .pak}), if the database lists them. */
		public Map<String, JsonPackageFile> files;
	}

    private static class Install {
        public String extract;
        public Map<String, String> extractmapping;
    }

    private static class ProcessedTags {
        public String release_date;
        public String title;
        public String filename;
        public List<String> dependencies = new ArrayList<>();
        /** The {@code depends=} tags, used only without {@code dependency=} tags. */
        public List<String> depends = new ArrayList<>();
        public String commandLine;
        public List<String> startMaps = new ArrayList<>();
        public String zipbasedir;
        public List<String> links = new ArrayList<>();
        public List<String> authors = new ArrayList<>();
        public List<PackageRelease.Provides> provides = new ArrayList<>();
        public boolean currentMainOfGroup;
        public boolean patch;
        public String mod;
        public List<String> types = new ArrayList<>();
    }

    /** A package's prerequisites as written in the database: its {@code dependency=} and {@code depends=} tag values. */
    private record PrerequisiteTags(List<String> dependency, List<String> depends) {
    }

    @Override
    public List<Requirement> parse(InputStream is) {
        List<JsonPackage> jsonPackages = parseJsonPackages(is);

        List<Requirement> result = new ArrayList<>(jsonPackages.size());
        HashMap<String, Requirement> packages = new HashMap<>();
        Map<de.haukerehfeld.quakeinjector.model.Package, PrerequisiteTags> prerequisiteTags = new HashMap<>();

        for (JsonPackage jsonPackage : jsonPackages) {
            de.haukerehfeld.quakeinjector.model.Package pkg;
            try {
                pkg = getPackage(jsonPackage, prerequisiteTags);
            } catch (PackageDatabaseParseException e) {
                System.err.printf("Cannot process package %s:%n%s%n%n",
                        jsonPackage.sha256, e.getMessage());

                continue;
            } catch (Exception e) {
                System.err.printf("Cannot process package %s:%n%s%n%n",
                        jsonPackage.sha256, e.getMessage());
                e.printStackTrace();
                continue;
            }
            result.add(pkg);
            packages.put(pkg.getId(), pkg);
        }

        resolveRequirements(prerequisiteTags, packages, result);

        // after the prerequisites: a startmap= tag may name a map a prerequisite brings
        for (Package pkg : prerequisiteTags.keySet()) {
            StartMapFallback.Result startMaps = StartMapFallback.choose(pkg);
            pkg.setStartmaps(startMaps.startmaps(), startMaps.source());
        }

        return result;
    }

    private de.haukerehfeld.quakeinjector.model.Package getPackage(JsonPackage jsonPackage, Map<de.haukerehfeld.quakeinjector.model.Package, PrerequisiteTags> prerequisiteTags) {
        var processedTags = processTags(jsonPackage.tags);

        Date releaseDate = null;
        try {
            releaseDate = dateParser.parse(processedTags.release_date);
        } catch (ParseException e) {
            throw new PackageDatabaseParseException("Cannot parse date '" + processedTags.release_date + "': " + e.getMessage());
        }

         var extractMapping = getExtractMapping(jsonPackage, processedTags);

        StringBuilder description = getDescription(jsonPackage, processedTags);

        List<String> urls = getDownloadUrls(jsonPackage, processedTags);

        String legacyId = stripExtension(processedTags.filename);

        PackageFileList supposedFileList = getSupposedFileList(legacyId, extractMapping, jsonPackage);
        PakContents pakContents = getPakContents(extractMapping, jsonPackage);

        var pkg = new de.haukerehfeld.quakeinjector.model.Package(
                legacyId,
                jsonPackage.sha256,
                processedTags.filename,
                urls,
                String.join(", ", processedTags.authors),
                processedTags.title,
                (int) (jsonPackage.bytes/1000L),
                releaseDate,
                false,
                (float) Math.random()*5, // TODO
                description.toString(),
                extractMapping,
                processedTags.commandLine,
                processedTags.startMaps, // the tags; parse picks the start maps once the prerequisites are known
                Collections.emptyList()
        );
		pkg.setSupposedFileList(supposedFileList);
		pkg.setPakContents(pakContents);
		pkg.setRelease(new PackageRelease(processedTags.provides, processedTags.currentMainOfGroup, processedTags.patch));
		pkg.setModTag(processedTags.mod);
		pkg.setTypes(processedTags.types);
        prerequisiteTags.put(pkg, new PrerequisiteTags(processedTags.dependencies, processedTags.depends));
        return pkg;
    }

	private PackageFileList getSupposedFileList(String id, ExtractMapping extractMapping, JsonPackage jsonPackage) {
		var list = new PackageFileList(id);

		if (jsonPackage.files == null) {
			return list;
		}
		for (Map.Entry<String, JsonPackageFile> jsonFile: jsonPackage.files.entrySet()) {
			String path;
			try {
				path = extractMapping.remap(jsonFile.getKey());
			} catch (Exception e) {
				System.err.println(e);
				throw e;
			}
			if (path == null) {
				continue;
			}
			var file = new FileInfo(path, 0, jsonFile.getValue().bytes);
			list.add(file);
		}

		return list;
	}

	/**
	 * The files of the archives whose contents the database lists, each placed in the archive's
	 * folder after the extract mapping (as the engine sees them).
	 */
	private PakContents getPakContents(ExtractMapping extractMapping, JsonPackage jsonPackage) {
		if (jsonPackage.files == null) {
			return PakContents.NONE;
		}
		Map<String, List<String>> contents = new LinkedHashMap<>();
		for (Map.Entry<String, JsonPackageFile> jsonFile : jsonPackage.files.entrySet()) {
			Map<String, JsonPackageFile> inner = jsonFile.getValue() != null ? jsonFile.getValue().files : null;
			if (inner == null) {
				continue;
			}
			String pakPath = extractMapping.remap(jsonFile.getKey());
			if (pakPath == null) {
				continue;
			}
			pakPath = pakPath.replace('\\', '/'); // as in the file list (FileInfo.clean)
			int slash = pakPath.lastIndexOf('/');
			String folder = slash < 0 ? "" : pakPath.substring(0, slash + 1);
			List<String> paths = new ArrayList<>();
			for (String innerPath : inner.keySet()) {
				String path = innerPath.replace('\\', '/');
				while (path.startsWith("/")) {
					path = path.substring(1);
				}
				if (!path.isEmpty() && !path.endsWith("/")) {
					paths.add(folder + path);
				}
			}
			contents.put(pakPath, paths);
		}
		return contents.isEmpty() ? PakContents.NONE : new PakContents(contents);
	}

	private ExtractMapping getExtractMapping(JsonPackage jsonPackage, ProcessedTags processedTags) {
		ExtractMapping mapping = new ExtractMapping();

		if (processedTags.zipbasedir != null) {
			mapping.addMapping("/", processedTags.zipbasedir);
		}

		Install install = jsonPackage.install;
		if (install != null) {
			if (install.extract != null) {
				mapping.addMapping("/", install.extract);
			}
			if (install.extractmapping != null) {
				for (Map.Entry<String, String> entry : install.extractmapping.entrySet()) {
					mapping.addMapping(entry.getKey(), entry.getValue());
				}
			}
		}

		return mapping;
	}

    private List<String> getDownloadUrls(JsonPackage jsonPackage, ProcessedTags processedTags) {
        List<String> urls = jsonPackage.urls;
        if (urls == null || urls.isEmpty()) {
            urls = Collections.singletonList(configuration.RepositoryBasePath.getRepositoryUrl(processedTags.filename, jsonPackage.sha256));
        }
        return urls;
    }

    private StringBuilder getDescription(JsonPackage jsonPackage, ProcessedTags processedTags) {
        StringBuilder description = new StringBuilder(jsonPackage.description);
        if (jsonPackage.notes != null && !jsonPackage.notes.isEmpty()) {
            description.append("<br /><br />Notes:<br />");
            description.append(String.join("<br /><br />", jsonPackage.notes));
        }
        description.append("<br /><br />Links:<ul>");
        description.append("<li><a href=\"")
                .append(configuration.mapWebpageBaseUrl.get())
                .append(jsonPackage.sha256)
                .append("\">Quaddicted</a></li>");

        if (processedTags.links != null && !processedTags.links.isEmpty()) {
            for (String link: processedTags.links) {
                int separatorIndex = link.indexOf("](");
                if (link.startsWith("[") && separatorIndex > 0 && link.endsWith(")")) {
                    String desc = link.substring(1, separatorIndex);
                    String href = link.substring(separatorIndex + 2, link.length() - 1);
                    description.append("<li><a href=\"").append(href).append("\">").append(desc).append("</a></li>");
                }
            }
        }
        description.append("</ul>");
        return description;
    }

    private List<JsonPackage> parseJsonPackages(InputStream is) {
        CollectionType type = objectMapper.getTypeFactory()
                .constructCollectionType(List.class, JsonPackage.class);
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        List<JsonPackage> jsonPackages;
        try {
            jsonPackages = objectMapper.readValue(is, type);
        } catch (IOException e) {
            throw new PackageDatabaseParseException(e);
        }
        return jsonPackages;
    }

    private String stripExtension(String filename) {
        int index = filename.lastIndexOf('.');
        if (index == -1) {
            return filename;
        }
        else {
            return filename.substring(0, index);
        }
    }

    private ProcessedTags processTags(List<String> tags) {
        ProcessedTags processed = new ProcessedTags();
        for (String tag: tags) {
            if (tag.startsWith("filename=")) {
                processed.filename = tag.substring("filename=".length());
            }
            if (tag.startsWith("dependency=")) {
                processed.dependencies.add(tag.substring("dependency=".length()));
            }
            if (tag.startsWith("depends=")) {
                processed.depends.add(tag.substring("depends=".length()));
            }
            if (tag.startsWith("commandline=")) {
                processed.commandLine = tag.substring("commandline=".length());
            }
            if (tag.startsWith("startmap=")) {
                processed.startMaps.add(tag.substring("startmap=".length()));
            }
            if (tag.startsWith("provides=")) {
                var provides = PackageRelease.Provides.parse(tag.substring("provides=".length()));
                if (provides != null) {
                    processed.provides.add(provides);
                }
            }
            if (tag.equals("current_main_group_package=yes")) {
                processed.currentMainOfGroup = true;
            }
            if (tag.equals("patch=yes")) {
                processed.patch = true;
            }
            if (tag.startsWith("mod=") && processed.mod == null) {
                processed.mod = tag.substring("mod=".length());
            }
            if (tag.startsWith("type=")) {
                processed.types.add(tag.substring("type=".length()));
            }
            if (tag.startsWith("zipbasedir=")) {
                processed.zipbasedir = tag.substring("zipbasedir=".length());
            }
            if (tag.startsWith("link=")) {
                processed.links.add(tag.substring("link=".length()));
            }
            if (tag.startsWith("title=")) {
                processed.title = tag.substring("title=".length());
            }
            if (tag.startsWith("author=")) {
                processed.authors.add(tag.substring("author=".length()));
            }
            if (tag.startsWith("release_date")) {
                processed.release_date = tag.substring("release_date=".length());
            }
        }
        return processed;
    }

    /**
     * Turns the prerequisite tags into requirements: the {@code dependency=} tags if there are any,
     * otherwise the {@code depends=} tags (newer entries only have those).
     * <p>
     * Each {@code dependency=<filenameId>}: the package with that filenameId, an official expansion, or an
     * {@link UnavailableRequirement}. A package in a release group is satisfied by a newer version of the
     * group too ({@link Resolver#thisVersionOrNewer}), unless the depending package is in the same group
     * (a patch or variant pointing at its base, e.g. quoth2pt2patch on quoth).
     * <p>
     * Each {@code depends=} ({@link DependsTag}): a SHA-256 as a {@code dependency=} on that package's
     * filenameId; the constraints on a release group other packages are in as a
     * {@link ReleaseGroupRequirement#inRange} (all constraints on the same releaseGroupId together, e.g.
     * {@code quoth>=2.0} and {@code quoth<2.2}); a releaseGroupId no other package is in, or a range no
     * provider is in, as an {@link UnavailableRequirement}. A {@code depends=} name is never a filenameId.
     *
     * @param list all packages, in the order of the database
     */
    private void resolveRequirements(Map<de.haukerehfeld.quakeinjector.model.Package, PrerequisiteTags> prerequisiteTags,
                                     Map<String, Requirement> packages,
                                     List<Requirement> list) {
        Resolver resolver = new Resolver(packages, list);
        for (Map.Entry<de.haukerehfeld.quakeinjector.model.Package, PrerequisiteTags> entry: prerequisiteTags.entrySet()) {
            Package current = entry.getKey();
            PrerequisiteTags tags = entry.getValue();
            List<Requirement> resolved = new ArrayList<>();
            if (!tags.dependency().isEmpty()) {
                for (String filenameId : tags.dependency()) {
                    resolved.add(resolver.byFilenameId(current, filenameId));
                }
            } else {
                for (String value : tags.depends()) {
                    resolved.addAll(resolver.byDepends(current, value));
                }
            }
            current.setRequirements(resolved);
        }
    }

    /** Looks up prerequisites in the whole package list; shares a requirement between packages where it can. */
    private class Resolver {
        private final Map<String, Requirement> packagesByFilenameId;
        private final Map<String, List<Package>> providersByReleaseGroupId = new HashMap<>();
        private final Map<String, Package> bySha256 = new HashMap<>();
        private final Map<String, ReleaseGroupRequirement> versions = new HashMap<>();
        private final Map<String, Requirement> ranges = new HashMap<>();

        Resolver(Map<String, Requirement> packagesByFilenameId, List<Requirement> list) {
            this.packagesByFilenameId = packagesByFilenameId;
            for (Requirement r : list) {
                if (r instanceof Package pkg) {
                    for (PackageRelease.Provides p : pkg.getRelease().provides()) {
                        providersByReleaseGroupId.computeIfAbsent(p.releaseGroupId(), id -> new ArrayList<>()).add(pkg);
                    }
                    if (pkg.getSha256() != null) {
                        bySha256.putIfAbsent(pkg.getSha256().toLowerCase(Locale.ROOT), pkg);
                    }
                }
            }
        }

        /** A {@code dependency=<filenameId>}. */
        Requirement byFilenameId(Package current, String filenameId) {
            Requirement resolved = packagesByFilenameId.get(filenameId);
            if (resolved == null) {
                resolved = OfficialExpansionRequirement.forMissingPackage(filenameId, configuration.EnginePath::get);
                packagesByFilenameId.put(filenameId, resolved);
                return resolved;
            }
            return resolved instanceof Package named ? thisVersionOrNewer(current, named) : resolved;
        }

        /** One {@code depends=} tag. */
        List<Requirement> byDepends(Package current, String value) {
            List<Requirement> resolved = new ArrayList<>();
            Map<String, List<VersionConstraint>> constraints = new LinkedHashMap<>();
            for (DependsTag.Part part : DependsTag.parse(value)) {
                if (part instanceof DependsTag.Sha256 sha) {
                    Package pkg = bySha256.get(sha.sha256());
                    resolved.add(pkg == null ? new UnavailableRequirement(sha.sha256()) : byFilenameId(current, pkg.getId()));
                } else if (part instanceof DependsTag.ReleaseGroupConstraint c) {
                    List<VersionConstraint> range = constraints.computeIfAbsent(c.releaseGroupId(), id -> new ArrayList<>());
                    if (c.constraint() != null) {
                        range.add(c.constraint());
                    }
                }
            }
            for (Map.Entry<String, List<VersionConstraint>> e : constraints.entrySet()) {
                resolved.add(inRange(current, e.getKey(), e.getValue()));
            }
            return resolved;
        }

        private Requirement inRange(Package current, String releaseGroupId, List<VersionConstraint> range) {
            List<Package> others = providersByReleaseGroupId.getOrDefault(releaseGroupId, List.of()).stream()
                .filter(p -> p != current).toList();
            String id = ReleaseGroupRequirement.rangeId(releaseGroupId, range);
            if (others.isEmpty()) {
                return new UnavailableRequirement(id);
            }
            if (current.getRelease().inReleaseGroup(releaseGroupId)) {
                // not shared: the package itself isn't one of the providers
                Requirement r = ReleaseGroupRequirement.inRange(releaseGroupId, range, others);
                return r != null ? r : new UnavailableRequirement(id);
            }
            return ranges.computeIfAbsent(id, key -> {
                Requirement r = ReleaseGroupRequirement.inRange(releaseGroupId, range, others);
                return r != null ? r : new UnavailableRequirement(key);
            });
        }

        /**
         * A dependency on a package by its filenameId that is in a release group (e.g. copper_v1_19, providing
         * copper=1.19, or the patch ad_v1_70patch1, providing ad=1.71): a newer version of the group satisfies
         * it too, so a {@link ReleaseGroupRequirement#atLeast}. The package itself if it is in no release group,
         * or if {@code current} is in the same group (a patch or variant on a package of its own group needs
         * exactly that one).
         */
        Requirement thisVersionOrNewer(Package current, Package named) {
            if (named.getRelease().provides().isEmpty()) {
                return named;
            }
            String releaseGroupId = named.getRelease().provides().get(0).releaseGroupId();
            if (current.getRelease().inReleaseGroup(releaseGroupId)) {
                return named;
            }
            return versions.computeIfAbsent(named.getId(),
                id -> ReleaseGroupRequirement.atLeast(named, releaseGroupId, providersByReleaseGroupId.get(releaseGroupId)));
        }
    }
}
