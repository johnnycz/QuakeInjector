# Database check (`feature.dbcheck`)

Finds logical errors in the entries of the package database, on the loaded package list. Read before changing it.

- Runs at startup when the setting `DatabaseCheck` (settings file only, default 0) is not 0: once the startup load is over (cached list, then the download, also when it failed), `QuakeInjector` chains it onto the future `PackageDatabaseService.loadCachedThenDownload` returns
- `PackageDatabaseCheckService` — main entry point: runs the check on the UI thread with a row in the install queue panel ("N errors in M packages, see database-check.txt") and writes the report to the log (`System.err`) and to `database-check.txt` in the working directory (overwritten each time; if it can't be written, the error is logged and the row says "report file not written")
- `DatabaseCheckReport` — the report's text: a summary (date, packages checked, count per kind), then one section per `DatabaseFinding.Kind` in the enum's order with the kind's `title` and `explanation` and one `package id: message` line per finding in the order of the package list; "none found" for a kind without findings
- `PackageDatabaseCheck` — `check` runs the checks over the package list and returns `DatabaseFinding`s (package id, `Kind` of check, message). Each check looks at one package (and its prerequisites) and goes by `Package.getSupposedFileList` (`PackageFiles`), so the extract mapping is applied as for an install:
  - `MapLocationCheck` — maps (`.bsp` files, except in a `progs` folder) must end up in `<game dir>/maps/`
  - `GameDirCheck` — the command line must load the game directories the maps are in, and every directory it asks for must get files from the package or its prerequisites (official expansions excepted). `model.EngineGameDirs`: `id1`, plus `-game <dir>`, `-hipnotic`, `-rogue`, `-quoth`, `-nehahra`
  - `StartMapCheck` — the tags `PackageMaps.checkTags` drops ("dropped", with the closest map when exactly one is within 2 edits) or uses without `.bsp`; when all tags were dropped, what the parser picked instead; and `StartMapSource.ALL_MAPS` (several maps, none with "start" in its name or named after the package)
  - `SafePathCheck` — every file must pass `SafePath`, otherwise installing fails
  - `PrerequisiteCheck` — every prerequisite must be a package, a release group or an official expansion (not an `UnavailableRequirement`). The other checks follow a release group prerequisite's chosen provider
  - `MissingModTagCheck` — a package without a `mod=` tag whose prerequisites (a release group, a package in the mod's group, one named like it) or command line game directory show a well-known mod (`Mod.isWellKnown`); not the official expansions (the database doesn't tag them) nor a mod's own packages, which provide it
  - `UndeclaredModDependencyCheck` — the command line loads a mod's game directory and the package puts files there, but no prerequisite provides the mod or puts files there. Built over the whole list: a directory belongs to the name most providers put files in, counting only `type=mod` packages if there are any (so `nullbear2` doesn't own `alk1.1/`); not reported: another version of the mod itself (most of its files are the providers', e.g. an older Tomb of Thunder, `ad_sepulcher` bundling AD), official expansions, `id1`, a package putting nothing there (`GameDirCheck` reports that)
- The database's `zipbasedir` tag and `install.extract` can't be compared here: the parsers merge both into one `ExtractMapping`, and `install.extract` wins

## Tests

`PackageDatabaseCheckTest` (one nested class per check, on entries built with `TestDatabase.Entry`), `PackageDatabaseCheckServiceTest` (the report's layout in the log and the file, row, file not writable, the `DatabaseCheck` setting), plus the startup load's future in `PackageDatabaseServiceTest`
