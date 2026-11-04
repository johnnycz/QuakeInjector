package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.TestDatabase.Entry;
import de.haukerehfeld.quakeinjector.feature.dbcheck.DatabaseFinding;
import de.haukerehfeld.quakeinjector.feature.dbcheck.DatabaseFinding.Kind;
import de.haukerehfeld.quakeinjector.feature.dbcheck.PackageDatabaseCheck;
import de.haukerehfeld.quakeinjector.model.ExtractMapping;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.Requirement;
import de.haukerehfeld.quakeinjector.model.UnavailableRequirement;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Logical errors in database entries, found on the package list as the parser builds it (so the
 * extract mapping is applied and prerequisites are resolved as in the app). Each test looks only at
 * the findings of the check it is about.
 */
public class PackageDatabaseCheckTest {

	@Nested
	class MapLocation {
		@Test
		public void mapInMapsFolderOfGameDirIsFine() {
			assertEquals(List.of(), messages(Kind.MAP_LOCATION, new Entry("jam").extract("{base}/jam/").files("maps/jam_e1m1.bsp")));
		}

		@Test
		public void mapInQuakeDirMapsFolderCannotBeLoaded() {
			assertEquals(List.of("maps/jam.bsp is not in <game dir>/maps/ and cannot be loaded"),
				messages(Kind.MAP_LOCATION, new Entry("jam").files("maps/jam.bsp")));
		}

		@Test
		public void mapDirectlyInGameDirCannotBeLoaded() {
			assertEquals(List.of("jam/jam.bsp is not in <game dir>/maps/ and cannot be loaded"),
				messages(Kind.MAP_LOCATION, new Entry("jam").extract("{base}/jam/").files("jam.bsp")));
		}

		@Test
		public void mapInOtherFolderOfGameDirCannotBeLoaded() {
			assertEquals(List.of("id1/jam/jam.bsp is not in <game dir>/maps/ and cannot be loaded"),
				messages(Kind.MAP_LOCATION, new Entry("jam").extract("{base}/id1/").files("jam/jam.bsp")));
		}

		@Test
		public void bspModelsInProgsAreNotMaps() {
			assertEquals(List.of(), messages(Kind.MAP_LOCATION, new Entry("jam").extract("{base}/jam/").files("progs/b_box.bsp")));
		}

		@Test
		public void ignoresCase() {
			assertEquals(List.of(), messages(Kind.MAP_LOCATION, new Entry("jam").extract("{base}/jam/").files("MAPS/JAM.BSP")));
			assertEquals(1, messages(Kind.MAP_LOCATION, new Entry("jam").extract("{base}/jam/").files("JAM.BSP")).size());
		}

		@Test
		public void otherFilesAreNotChecked() {
			assertEquals(List.of(), messages(Kind.MAP_LOCATION, new Entry("jam").extract("{base}/").files("readme.txt", "pak0.pak")));
		}

		@Test
		public void extractMappingIsApplied() {
			assertEquals(List.of(), messages(Kind.MAP_LOCATION,
				new Entry("jam").extract("{base}/jam/").map("jam.bsp", "{base}/jam/maps/jam.bsp").files("jam.bsp")));
		}
	}

	@Nested
	class GameDir {
		@Test
		public void mapsInTheGameDirOfTheCommandLineAreFine() {
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("jam").extract("{base}/jam/").commandline("-game jam").files("maps/jam1.bsp")));
		}

		@Test
		public void mapsInId1NeedNoCommandLine() {
			assertEquals(List.of(), messages(Kind.GAME_DIR, new Entry("jam").extract("{base}/id1/").files("maps/jam1.bsp")));
		}

		@Test
		public void mapsInAGameDirWithoutCommandLine() {
			assertEquals(List.of("1 map in jam/maps/, but there is no command line (needs -game jam)"),
				messages(Kind.GAME_DIR, new Entry("jam").extract("{base}/jam/").files("maps/jam1.bsp")));
		}

		@Test
		public void mapsInAnotherGameDirThanTheCommandLineLoads() {
			assertEquals(List.of(
					"2 maps in jam/maps/, but the command line \"-game other\" doesn't load jam/ (needs -game jam)",
					"the command line \"-game other\" loads other/, but neither the package nor its prerequisites put files there"),
				messages(Kind.GAME_DIR, new Entry("jam").extract("{base}/jam/").commandline("-game other")
					.files("maps/jam1.bsp", "maps/jam2.bsp")));
		}

		@Test
		public void modSwitchesLoadTheirDirectories() {
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("q").extract("{base}/").commandline("-hipnotic -game quoth").files("quoth/maps/q1.bsp")));
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("q").extract("{base}/").commandline("-quoth").files("quoth/maps/q1.bsp")));
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("q").extract("{base}/").commandline("-heapsize 64000  -nehahra").files("nehahra/maps/n1.bsp")));
		}

		@Test
		public void ignoresCase() {
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("jam").extract("{base}/").commandline("-GAME Jam").files("JAM/maps/jam1.bsp")));
		}

		@Test
		public void aGameDirFromAPrerequisiteIsFine() {
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("map").extract("{base}/quoth/").commandline("-game quoth").dependencies("quoth").files("maps/m.bsp"),
				new Entry("quoth").extract("{base}/quoth/").files("pak0.pak")));
		}

		@Test
		public void aGameDirFromAPrerequisiteOfAPrerequisiteIsFine() {
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("map").extract("{base}/id1/").commandline("-game base").dependencies("middle").files("maps/m.bsp"),
				new Entry("middle").extract("{base}/id1/").dependencies("base").files("maps/mid.bsp"),
				new Entry("base").extract("{base}/base/").files("pak0.pak")));
		}

		@Test
		public void aGameDirNothingPutsFilesIn() {
			assertEquals(List.of("the command line \"-game quoth\" loads quoth/, but neither the package nor its prerequisites put files there"),
				messages(Kind.GAME_DIR, new Entry("map").extract("{base}/id1/").commandline("-game quoth").files("maps/m.bsp")));
		}

		@Test
		public void officialExpansionsAreTheUsers() {
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("map").extract("{base}/").commandline("-game mg1").files("mg1/maps/m.bsp")));
			assertEquals(List.of(), messages(Kind.GAME_DIR,
				new Entry("map").extract("{base}/id1/").commandline("-hipnotic").files("maps/m.bsp")));
		}
	}

	@Nested
	class StartMap {
		@Test
		public void startMapWithMapFileIsFine() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("jam").extract("{base}/id1/").startmaps("jam1").files("maps/jam1.bsp")));
		}

		@Test
		public void startMapWithoutMapFile() {
			assertEquals(List.of("start map jam2 has no maps/jam2.bsp in the package or its prerequisites, dropped (closest map: jam1)"),
				messages(Kind.START_MAP, new Entry("jam").extract("{base}/id1/").startmaps("jam1", "jam2").files("maps/jam1.bsp")));
		}

		@Test
		public void eachStartMapIsReportedOnce() {
			assertEquals(1, messages(Kind.START_MAP,
				new Entry("jam").extract("{base}/id1/").startmaps("jam1", "jam2", "jam2", "JAM2").files("maps/jam1.bsp")).size());
		}

		@Test
		public void ignoresCase() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("jam").extract("{base}/id1/").startmaps("Jam1").files("MAPS/JAM1.BSP")));
		}

		@Test
		public void startMapInASubfolderOfMaps() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("jam").extract("{base}/id1/").startmaps("jam/jam1").files("maps/jam/jam1.bsp")));
		}

		@Test
		public void startMapEndingInBsp() {
			assertEquals(List.of("start map jam1.bsp ends in .bsp, used as jam1"),
				messages(Kind.START_MAP, new Entry("jam").extract("{base}/id1/").startmaps("jam1.bsp").files("maps/jam1.bsp")));
		}

		@Test
		public void startMapFromAPrerequisite() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("patch").extract("{base}/id1/").startmaps("base1").dependencies("base").files("progs.dat"),
				new Entry("base").extract("{base}/id1/").startmaps("base1").files("maps/base1.bsp")));
		}

		@Test
		public void withoutTagAnyMapTheParserCanPickIsFine() {
			// one map, maps with "start", the map named after the package, no maps at all
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("one").extract("{base}/id1/").files("maps/other.bsp"),
				new Entry("starts").extract("{base}/id1/").files("maps/a.bsp", "maps/jamstart.bsp"),
				new Entry("named").extract("{base}/id1/").files("maps/a.bsp", "maps/named.bsp"),
				new Entry("none").extract("{base}/none/").files("progs.dat")));
		}

		@Test
		public void withoutTagSeveralMapsAndNoneToPickIsReported() {
			assertEquals(List.of("no startmap= tag and 3 maps to choose from, none with \"start\" in its name"
					+ " or named after the package: a, b, c"),
				messages(Kind.START_MAP, new Entry("jam").extract("{base}/id1/")
					.files("maps/b.bsp", "maps/a.bsp").pak("pak0.pak", "maps/c.bsp")));
		}

		@Test
		public void skippedWithAnUnlistedPakFile() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("jam").extract("{base}/jam/").startmaps("jam1").files("pak0.pak")));
		}

		@Test
		public void startMapInAListedPak() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("jam").extract("{base}/jam/").startmaps("jam1").pak("pak0.pak", "maps/jam1.bsp")));
		}

		@Test
		public void startMapMissingDespiteListedPaks() {
			assertEquals(List.of("start map jam2 has no maps/jam2.bsp in the package or its prerequisites, dropped (closest map: jam1)",
					"all startmap= tags dropped, start map from the package's maps: jam1"),
				messages(Kind.START_MAP,
					new Entry("jam").extract("{base}/jam/").startmaps("jam2").pak("pak0.pak", "maps/jam1.bsp")));
		}

		@Test
		public void allTagsDroppedAndSeveralMapsToChooseFrom() {
			assertEquals(List.of("start map x has no maps/x.bsp in the package or its prerequisites, dropped",
					"all startmap= tags dropped and 2 maps to choose from, none with \"start\" in its name or named after the package: abc, def"),
				messages(Kind.START_MAP, new Entry("jam").extract("{base}/id1/").startmaps("x").files("maps/def.bsp", "maps/abc.bsp")));
		}

		@Test
		public void allTagsDroppedAndNoMaps() {
			assertEquals(List.of("start map x has no maps/x.bsp in the package or its prerequisites, dropped",
					"all startmap= tags dropped and the package has no maps, start map is the package id: mod"),
				messages(Kind.START_MAP, new Entry("mod").extract("{base}/mod/").startmaps("x").files("progs.dat")));
		}

		@Test
		public void noHintWhenSeveralMapsAreClose() {
			assertEquals(List.of("start map jam3 has no maps/jam3.bsp in the package or its prerequisites, dropped"),
				messages(Kind.START_MAP,
					new Entry("jam").extract("{base}/id1/").startmaps("start", "jam3").files("maps/start.bsp", "maps/jam1.bsp", "maps/jam2.bsp")));
		}

		@Test
		public void startMapInAPrerequisitesPak() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("patch").extract("{base}/mod/").startmaps("base1").dependencies("base").files("progs.dat"),
				new Entry("base").extract("{base}/mod/").startmaps("base1").pak("pak0.pak", "maps/base1.bsp")));
		}

		@Test
		public void quakesOwnMapsAreThere() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("mod").extract("{base}/mod/").commandline("-game mod").startmaps("start", "e1m1", "E4M8", "dm6").files("progs.dat")));
		}

		@Test
		public void skippedForOfficialExpansions() {
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("mod").extract("{base}/mod/").commandline("-hipnotic -game mod").startmaps("hip1m1").files("progs.dat")));
			assertEquals(List.of(), messages(Kind.START_MAP,
				new Entry("mod").extract("{base}/rogue/").dependencies("rogue").startmaps("r1m1").files("progs.dat")));
		}
	}

	@Nested
	class SafePaths {
		@Test
		public void pathsInsideTheQuakeDirectoryAreFine() {
			assertEquals(List.of(), messages(Kind.UNSAFE_PATH,
				new Entry("jam").extract("{base}/jam/").files("maps/jam1.bsp", "a/../b.txt")));
		}

		@Test
		public void pathOutsideTheQuakeDirectory() {
			assertEquals(List.of("../evil.dll leads outside the Quake directory, installing fails"),
				messages(Kind.UNSAFE_PATH, new Entry("jam").extract("{base}/../").files("evil.dll")));
		}
	}

	@Nested
	class Prerequisites {
		@Test
		public void prerequisitesInTheDatabaseAndOfficialExpansionsAreFine() {
			assertEquals(List.of(), messages(Kind.MISSING_PREREQUISITE,
				new Entry("map").extract("{base}/id1/").dependencies("base", "hipnotic").files("maps/m.bsp"),
				new Entry("base").extract("{base}/id1/").files("progs.dat")));
		}

		@Test
		public void prerequisiteNotInTheDatabase() {
			assertEquals(List.of("prerequisite drake is not in the package database"),
				messages(Kind.MISSING_PREREQUISITE, new Entry("map").extract("{base}/id1/").dependencies("drake").files("maps/m.bsp")));
		}

		@Test
		public void aReleaseGroupIsNotMissing() {
			assertEquals(List.of(), messages(Kind.MISSING_PREREQUISITE,
				new Entry("map").extract("{base}/id1/").tags("depends=('drake')").files("maps/m.bsp"),
				new Entry("drakebeta2021").extract("{base}/drake/").tags("provides='drake=2.0'").files("pak0.pak")));
		}

		@Test
		public void theOtherChecksFollowTheChosenProvider() {
			Entry map = new Entry("map").extract("{base}/drake/").commandline("-game drake").tags("depends=('drake')")
				.startmaps("drakestart").files("maps/m.bsp");
			Entry old = new Entry("drake290111").extract("{base}/old/").tags("provides='drake=1.0'").files("x.txt");
			Entry chosen = new Entry("drakebeta2021").extract("{base}/drake/")
				.tags("provides='drake=2.0'", "current_main_group_package=yes").files("maps/drakestart.bsp");

			assertEquals(List.of(), check(map, old, chosen).stream()
				.filter(f -> f.kind() == Kind.START_MAP && f.packageId().equals("map")).toList());
			Entry map2 = new Entry("map2").extract("{base}/id1/").commandline("-game drake").tags("depends=('drake')").files("maps/m.bsp");
			assertEquals(List.of(), check(map2, old, chosen).stream()
				.filter(f -> f.kind() == Kind.GAME_DIR && f.packageId().equals("map2")).toList(),
				"drake/ comes from the chosen provider");
		}
	}

	@Nested
	class MissingModTag {
		private final Entry quoth = new Entry("quoth2pt2full").extract("{base}/quoth/")
			.tags("provides='quoth=2.2'", "type=mod").files("pak0.pak");

		@Test
		public void aPrerequisiteThatIsAWellKnownMod() {
			assertEquals(List.of("no mod= tag, but built on Quoth (prerequisite quoth)"), messages(Kind.MISSING_MOD_TAG,
				new Entry("map").extract("{base}/quoth/").commandline("-hipnotic -game quoth").tags("depends=('quoth')")
					.files("maps/m.bsp"),
				quoth));
		}

		@Test
		public void aPrerequisitePackageNamedLikeTheMod() {
			assertEquals(List.of("no mod= tag, but built on Nehahra (prerequisite nehahra)"), messages(Kind.MISSING_MOD_TAG,
				new Entry("map").extract("{base}/id1/").dependencies("nehahra").files("maps/m.bsp"),
				new Entry("nehahra").extract("{base}/nehahra/").files("pak0.pak")));
		}

		@Test
		public void theCommandLinesGameDirectory() {
			assertEquals(List.of("no mod= tag, but built on Arcane Dimensions (command line loads ad/)"),
				messages(Kind.MISSING_MOD_TAG, new Entry("map").extract("{base}/ad/").commandline("-game ad").files("maps/m.bsp")));
		}

		@Test
		public void aTaggedPackageIsFine() {
			assertEquals(List.of(), messages(Kind.MISSING_MOD_TAG,
				new Entry("map").extract("{base}/quoth/").dependencies("quoth").tags("mod=quoth").files("maps/m.bsp"),
				quoth));
		}

		@Test
		public void officialExpansionsAModsOwnPackagesAndOtherModsArentReported() {
			assertEquals(List.of(), messages(Kind.MISSING_MOD_TAG,
				new Entry("hip").extract("{base}/hipnotic/").commandline("-hipnotic").dependencies("hipnotic").files("maps/h.bsp"),
				new Entry("copper_v1_30").extract("{base}/").commandline("-game copper")
					.tags("provides='copper=1.30'", "type=mod").files("copper/progs.dat"),
				new Entry("own").extract("{base}/own/").commandline("-game own").files("maps/o.bsp")));
		}
	}

	@Nested
	class UndeclaredModDependency {
		private final Entry copper = new Entry("copper_v1_30").extract("{base}/")
			.tags("provides='copper=1.30'", "type=mod").files("copper/progs.dat", "copper/pak0.pak");

		@Test
		public void aMapInAModsDirectoryWithoutTheModAsPrerequisite() {
			assertEquals(List.of("the command line loads copper/ and the package puts files there, but no prerequisite"
					+ " brings Copper (copper)"),
				messages(Kind.UNDECLARED_MOD_DEPENDENCY,
					new Entry("map").extract("{base}/copper/").commandline("-game copper").files("maps/m.bsp"), copper));
		}

		@Test
		public void withTheModAsPrerequisiteItIsFine() {
			assertEquals(List.of(), messages(Kind.UNDECLARED_MOD_DEPENDENCY,
				new Entry("map").extract("{base}/copper/").commandline("-game copper").dependencies("copper_v1_30")
					.files("maps/m.bsp"),
				copper));
		}

		@Test
		public void aPackagePuttingNothingThereIsLeftToTheGameDirCheck() {
			assertEquals(List.of(), messages(Kind.UNDECLARED_MOD_DEPENDENCY,
				new Entry("map").extract("{base}/id1/").commandline("-game copper").files("maps/m.bsp"), copper));
		}

		@Test
		public void aMapPackProvidingItsOwnNameDoesntOwnTheModsDirectory() {
			assertEquals(List.of(), messages(Kind.UNDECLARED_MOD_DEPENDENCY,
				new Entry("alkaline1.1").extract("{base}/alk1.1/").commandline("-game alk1.1")
					.tags("provides='alkaline=1.10'", "type=mod").files("progs.dat"),
				new Entry("nullbear2").extract("{base}/alk1.1/").commandline("-game alk1.1").dependencies("alkaline1.1")
					.tags("provides='nullbear2=1.0'", "type=map").files("maps/nb1.bsp"),
				new Entry("nullbear2v12").extract("{base}/alk1.1/").commandline("-game alk1.1").dependencies("alkaline1.1")
					.tags("provides='nullbear2=1.2'", "type=map").files("maps/nb2.bsp")));
		}

		@Test
		public void anotherVersionOfTheModItselfIsFine() {
			assertEquals(List.of(), messages(Kind.UNDECLARED_MOD_DEPENDENCY,
				new Entry("tot_old").extract("{base}/").commandline("-game tot")
					.tags("type=mod").files("tot/progs.dat", "tot/pak0.pak", "tot/maps/old.bsp"),
				new Entry("tot").extract("{base}/").commandline("-game tot")
					.tags("provides='tot=2.0'", "type=mod").files("tot/progs.dat", "tot/pak0.pak", "tot/maps/new.bsp")));
		}

		@Test
		public void officialExpansionDirectoriesAreNotReported() {
			assertEquals(List.of(), messages(Kind.UNDECLARED_MOD_DEPENDENCY,
				new Entry("hippack").extract("{base}/hipnotic/").tags("provides='hippack=1.0'").files("maps/hp.bsp"),
				new Entry("hipmap").extract("{base}/hipnotic/").commandline("-hipnotic").files("maps/hm.bsp")));
		}
	}

	@Test
	public void reportsEveryPackageInListOrder() {
		List<DatabaseFinding> findings = check(
			new Entry("a").extract("{base}/id1/").startmaps("a1").files("maps/a1.bsp", "a2.bsp").dependencies("x"),
			new Entry("b").extract("{base}/b/").startmaps("b").files("b.bsp"));

		assertEquals(List.of("a MAP_LOCATION", "a MISSING_PREREQUISITE", "b MAP_LOCATION", "b START_MAP", "b START_MAP"),
			findings.stream().map(f -> f.packageId() + " " + f.kind()).toList());
	}

	@Test
	public void skipsRequirementsThatAreNotPackagesAndPackagesWithoutFileList() {
		Package noFileList = new Package("nofiles", "ab", "nofiles.zip", List.of(), "someone", "No files", 1, null,
			false, 0, "", new ExtractMapping(), null, List.of(), List.of());
		List<Requirement> list = new ArrayList<>();
		list.add(new UnavailableRequirement("missing"));
		list.add(noFileList);

		assertEquals(List.of(), PackageDatabaseCheck.check(list));
	}

	private static List<String> messages(Kind kind, Entry... entries) {
		return check(entries).stream().filter(f -> f.kind() == kind).map(DatabaseFinding::message).toList();
	}

	private static List<DatabaseFinding> check(Entry... entries) {
		return PackageDatabaseCheck.check(TestDatabase.parse(Entry.database(entries)));
	}
}
