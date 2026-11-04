package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.TestDatabase.Entry;
import de.haukerehfeld.quakeinjector.model.FileInfo;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.StartMapSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The start maps the parser picks for a package: its startmap= tags whose map is there (in the package
 * or its prerequisites, loose or in a listed archive) or can't be checked, otherwise from its own maps.
 */
public class StartMapFallbackTest {
	@Test
	public void tagsWinAndStartComesFirst() {
		Package pkg = parse(new Entry("jam").extract("{base}/id1/").startmaps("jam2", "jamstart")
			.files("maps/other.bsp", "maps/jam2.bsp", "maps/jamstart.bsp"));
		assertEquals(List.of("jamstart", "jam2"), pkg.getStartmaps());
		assertEquals(StartMapSource.TAG, pkg.getStartMapSource());
	}

	@Test
	public void tagWithoutMapIsDroppedTheOthersKept() {
		Package pkg = parse(new Entry("coag").extract("{base}/coag/").startmaps("start", "chain3", "discoag02", "jesus")
			.pak("pak0.pak", "maps/start.bsp", "maps/chain3.bsp", "maps/discoag2.bsp", "maps/jesus.bsp"));
		assertEquals(List.of("start", "chain3", "jesus"), pkg.getStartmaps());
		assertEquals(StartMapSource.TAG, pkg.getStartMapSource());
		assertEquals(List.of("start", "chain3", "discoag02", "jesus"), pkg.getStartmapTags());
	}

	@Test
	public void allTagsWithoutMapFallBackToThePackagesMaps() {
		Package pkg = parse(new Entry("mahoganyb1").extract("{base}/id1/").startmaps("mahagony").files("maps/mahogany.bsp"));
		assertEquals(List.of("mahogany"), pkg.getStartmaps());
		assertEquals(StartMapSource.SINGLE_MAP, pkg.getStartMapSource());
	}

	@Test
	public void tagEndingInBspIsUsedWithout() {
		Package pkg = parse(new Entry("ff").extract("{base}/id1/").startmaps("fourfeather.BSP").files("maps/fourfeather.bsp"));
		assertEquals(List.of("fourfeather"), pkg.getStartmaps());
		assertEquals(StartMapSource.TAG, pkg.getStartMapSource());
	}

	@Test
	public void tagMatchesInAnyCaseAndCountsOnce() {
		Package pkg = parse(new Entry("jam").extract("{base}/id1/").startmaps("Jam1", "JAM1", "jam1").files("maps/jam1.bsp", "maps/jam2.bsp"));
		assertEquals(List.of("Jam1"), pkg.getStartmaps());
	}

	@Test
	public void tagInASubfolderOfMaps() {
		Package pkg = parse(new Entry("jam").extract("{base}/id1/").startmaps("jam/jam1").files("maps/jam/jam1.bsp", "maps/x.bsp"));
		assertEquals(List.of("jam/jam1"), pkg.getStartmaps());
	}

	@Test
	public void tagForAMapOfAPrerequisiteAlsoInItsPak() {
		List<Package> pkgs = parseAll(
			new Entry("patch").extract("{base}/mod/").startmaps("base1").dependencies("base").files("progs.dat", "maps/patched.bsp"),
			new Entry("base").extract("{base}/mod/").startmaps("base1").pak("pak0.pak", "maps/base1.bsp"));
		assertEquals(List.of("base1"), pkgs.get(0).getStartmaps());
		assertEquals(StartMapSource.TAG, pkgs.get(0).getStartMapSource());
		assertEquals(List.of("base1"), pkgs.get(1).getStartmaps());
	}

	@Test
	public void tagsThatCantBeCheckedAreKept() {
		// a pak the database doesn't list
		assertEquals(List.of("jam1"),
			parse(new Entry("jam").extract("{base}/jam/").startmaps("jam1").files("pak0.pak", "maps/other.bsp")).getStartmaps());
		// in a prerequisite
		assertEquals(List.of("base1"), parseAll(
			new Entry("patch").extract("{base}/mod/").startmaps("base1").dependencies("base").files("progs.dat"),
			new Entry("base").extract("{base}/mod/").files("pak0.pak")).get(0).getStartmaps());
		// Quake's own maps
		assertEquals(List.of("e1m1"),
			parse(new Entry("mod").extract("{base}/mod/").startmaps("e1m1").files("progs.dat")).getStartmaps());
		// an official expansion
		assertEquals(List.of("hip1m1"),
			parse(new Entry("mod").extract("{base}/mod/").commandline("-hipnotic -game mod").startmaps("hip1m1").files("progs.dat")).getStartmaps());
	}

	@Test
	public void theOnlyMap() {
		Package pkg = parse(new Entry("crunixrune").extract("{base}/id1/maps/").files("crunixpu.bsp", "crunixpu.txt"));
		assertEquals(List.of("crunixpu"), pkg.getStartmaps());
		assertEquals(StartMapSource.SINGLE_MAP, pkg.getStartMapSource());
	}

	@Test
	public void theOnlyMapInAPakWithTheExtractMapping() {
		Package pkg = parse(new Entry("mymod").extract("{base}/mymod/").files("progs.dat").pak("pak0.pak", "maps/mm1.bsp", "progs/x.mdl"));
		assertEquals(List.of("mm1"), pkg.getStartmaps());
		assertEquals(StartMapSource.SINGLE_MAP, pkg.getStartMapSource());
	}

	@Test
	public void keepsTheCaseOfTheFileName() {
		assertEquals(List.of("MyMap"), parse(new Entry("jam").extract("{base}/id1/").files("maps/MyMap.bsp")).getStartmaps());
	}

	@Test
	public void brushModelsSubfoldersAndProgsAreNotMaps() {
		Package pkg = parse(new Entry("mod").extract("{base}/mod/").files(
			"maps/b_batt0.bsp", "maps/B_SHELL1.BSP", "maps/debris/brick01.bsp", "progs/box.bsp", "maps/mod1.bsp", "mod2.bsp"));
		assertEquals(List.of("mod1"), pkg.getStartmaps());
	}

	@Test
	public void sameMapLooseAndInAPakCountsOnce() {
		Package pkg = parse(new Entry("jam").extract("{base}/jam/").files("maps/jam1.bsp").pak("pak0.pak", "maps/JAM1.bsp"));
		assertEquals(List.of("jam1"), pkg.getStartmaps());
		assertEquals(StartMapSource.SINGLE_MAP, pkg.getStartMapSource());
	}

	@Test
	public void severalMapsTheOnesWithStartExactStartFirst() {
		Package pkg = parse(new Entry("jam").extract("{base}/jam/").files("maps/a.bsp", "maps/jam_start.bsp")
			.pak("pak0.pak", "maps/Start.bsp", "maps/b.bsp"));
		assertEquals(List.of("Start", "jam_start"), pkg.getStartmaps());
		assertEquals(StartMapSource.START_NAMED, pkg.getStartMapSource());
	}

	@Test
	public void severalMapsTheOneNamedAfterThePackage() {
		Package pkg = parse(new Entry("jam").extract("{base}/id1/").files("maps/a.bsp", "maps/Jam.bsp", "maps/z.bsp"));
		assertEquals(List.of("Jam"), pkg.getStartmaps());
		assertEquals(StartMapSource.PACKAGE_ID, pkg.getStartMapSource());
	}

	@Test
	public void severalMapsAndNothingToPickListsAllSorted() {
		Package pkg = parse(new Entry("jam").extract("{base}/id1/").files("maps/c.bsp", "maps/B.bsp", "maps/a.bsp"));
		assertEquals(List.of("a", "B", "c"), pkg.getStartmaps());
		assertEquals(StartMapSource.ALL_MAPS, pkg.getStartMapSource());
	}

	@Test
	public void noMapsThePackageId() {
		Package pkg = parse(new Entry("mod").extract("{base}/mod/").files("progs.dat", "pak0.pak"));
		assertEquals(List.of("mod"), pkg.getStartmaps());
		assertEquals(StartMapSource.NO_MAPS, pkg.getStartMapSource());
	}

	@Test
	public void pakContentsAreReadButNotInTheFileList() {
		Package pkg = parse(new Entry("mod").extract("{base}/mod/").files("progs.dat").pak("pak0.pak", "maps/m1.bsp", "gfx/x.lmp"));
		assertTrue(pkg.getPakContents().isListed("mod/pak0.pak"));
		assertEquals(List.of("mod/maps/m1.bsp", "mod/gfx/x.lmp"), pkg.getPakContents().paths("mod/pak0.pak"));
		List<String> files = new ArrayList<>();
		for (FileInfo f : pkg.getSupposedFileList()) {
			files.add(f.getName());
		}
		assertEquals(List.of("mod/progs.dat", "mod/pak0.pak"), files);
	}

	@Test
	public void anUnlistedPakIsNotListed() {
		Package pkg = parse(new Entry("mod").extract("{base}/mod/").files("pak0.pak"));
		assertFalse(pkg.getPakContents().isListed("mod/pak0.pak"));
	}

	private static Package parse(Entry entry) {
		return parseAll(entry).get(0);
	}

	private static List<Package> parseAll(Entry... entries) {
		List<Package> pkgs = new ArrayList<>();
		for (var r : TestDatabase.parse(Entry.database(entries))) {
			pkgs.add((Package) r);
		}
		return pkgs;
	}
}
