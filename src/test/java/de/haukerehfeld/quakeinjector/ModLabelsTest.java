package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.TestDatabase.Entry;
import de.haukerehfeld.quakeinjector.model.Mod;
import de.haukerehfeld.quakeinjector.model.ModLabels;
import de.haukerehfeld.quakeinjector.model.ModLabels.Kind;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.Requirement;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Which mod a package is for (the Mod column), from packages as the parser reads them: the sources and
 * their order, the popularity threshold, names.
 */
public class ModLabelsTest {

	// --- the mods a package is for ---

	@Test
	public void theModTagComesFirst() {
		Package pkg = only(new Entry("map").tags("mod=copper").commandline("-game ad"));

		assertEquals(List.of("copper", "ad"), ids(ModLabels.candidates(pkg)));
	}

	@Test
	public void namesForArcaneDimensionsAndOtherAliases() {
		assertEquals("ad", Mod.of("arcanedimensions").id());
		assertEquals("ad", Mod.of("AD").id());
		assertEquals("rubicon", Mod.of("rubicon2").id());
		assertEquals("alkaline", Mod.of("alk1.2").id());
	}

	@Test
	public void wellKnownModsHaveShortAndFullNames() {
		assertEquals(new Mod("ad", "AD", "Arcane Dimensions"), Mod.of("ad"));
		assertEquals(new Mod("hipnotic", "SoA", "Scourge of Armagon (Mission Pack 1)"), Mod.of("hipnotic"));
		assertEquals(new Mod("rogue", "DoE", "Dissolution of Eternity (Mission Pack 2)"), Mod.of("rogue"));
	}

	@Test
	public void otherModsAreShownByTheirId() {
		assertEquals(new Mod("tombofthunder", "tombofthunder", "tombofthunder"), Mod.of("TombOfThunder"));
	}

	@Test
	public void namesThatArentPlainIdentifiersAreIgnored() {
		assertNull(Mod.of("<html><img src='file://server/x'>"));
		assertNull(Mod.of("two words"));
		assertNull(Mod.of(""));
		assertNull(Mod.of(null));

		Package pkg = only(new Entry("map").tags("mod=<html><b>bold</b>"));
		assertEquals(List.of(), ModLabels.candidates(pkg));
	}

	@Test
	public void prerequisitesGiveWhatTheyProvide() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("quoth2pt2full", "copper_v1_19", "hipnotic"),
			new Entry("quoth2pt2full").tags("provides='quoth=2.2'", "current_main_group_package=yes"),
			new Entry("copper_v1_19").tags("provides='copper=1.19'"));

		assertEquals(List.of("quoth", "copper", "hipnotic"), ids(ModLabels.candidates(pkg(list, "map"))));
	}

	@Test
	public void prerequisitePackagesInNoReleaseGroupComeAfterReleaseGroups() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("nehahra", "ad_v1_50final"),
			new Entry("nehahra"),
			new Entry("ad_v1_50final").tags("provides='ad=1.50'"));

		assertEquals(List.of("ad", "nehahra"), ids(ModLabels.candidates(pkg(list, "map"))));
	}

	@Test
	public void theCommandLinesGameDirectoriesLastFirst() {
		assertEquals(List.of("quoth", "hipnotic"),
			ids(ModLabels.candidates(only(new Entry("map").commandline("-hipnotic -game quoth")))));
		assertEquals(List.of("rotcs", "nehahra"),
			ids(ModLabels.candidates(only(new Entry("map").commandline("-nehahra -game rotcs +gamedir rotcs")))));
	}

	@Test
	public void plainQuakeHasNone() {
		assertEquals(List.of(), ModLabels.candidates(only(new Entry("map").commandline("-heapsize 64000"))));
		assertEquals(List.of(), ModLabels.candidates(only(new Entry("map").commandline("-game id1"))));
	}

	// --- labels and the threshold ---

	@Test
	public void aModOfFivePackagesGetsALabel() {
		ModLabels labels = labels(copperMaps(5));

		assertEquals(new ModLabels.Label(Kind.MOD, Mod.of("copper")), labels.labelOf(pkg(lastList, "c1")));
	}

	@Test
	public void aModOfFourPackagesIsCustomForAPackageTaggedTypeMod() {
		Entry[] entries = copperMaps(4);
		entries[0].tags("type=mod");
		ModLabels labels = labels(entries);

		assertEquals(Kind.CUSTOM, labels.labelOf(pkg(lastList, "c1")).kind());
		assertSame(ModLabels.Label.NONE, labels.labelOf(pkg(lastList, "c2")), "no type=mod: no custom badge");
	}

	@Test
	public void ownGameDirectoryWithoutTypeModIsntCustom() {
		ModLabels labels = labels(
			new Entry("own").commandline("-game own").tags("type=map"),
			new Entry("ownep").commandline("-game ownep").tags("type=episode"));

		assertSame(ModLabels.Label.NONE, labels.labelOf(pkg(lastList, "own")));
		assertEquals(new ModLabels.Label(Kind.NONE, null, "episode"), labels.labelOf(pkg(lastList, "ownep")),
			"only the type");
	}

	@Test
	public void theFirstModThatPassesTheThresholdIsTheLabel() {
		List<Entry> entries = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			entries.add(new Entry("neh" + i).commandline("-nehahra -game own" + i));
		}
		ModLabels labels = labels(entries.toArray(new Entry[0]));

		assertEquals(Mod.of("nehahra"), labels.labelOf(pkg(lastList, "neh1")).mod(), "not its own directory");
		assertEquals(Kind.MOD, labels.labelOf(pkg(lastList, "neh1")).kind());
	}

	@Test
	public void plainQuakeHasNoLabel() {
		ModLabels labels = labels(new Entry("map"));

		assertSame(ModLabels.Label.NONE, labels.labelOf(pkg(lastList, "map")));
	}

	// --- package types ---

	@Test
	public void theTypeComesWithCustomAndWithPlainQuake() {
		ModLabels labels = labels(
			new Entry("ownep").commandline("-game ownep").tags("type=episode", "type=mod"),
			new Entry("plainep").tags("type=episode", "type=map"),
			new Entry("jam").tags("type=mapjam"));

		assertEquals(new ModLabels.Label(Kind.CUSTOM, Mod.of("ownep"), "episode"), labels.labelOf(pkg(lastList, "ownep")));
		assertEquals(new ModLabels.Label(Kind.NONE, null, "episode"), labels.labelOf(pkg(lastList, "plainep")),
			"a type without a mod");
		assertEquals("mapjam", labels.labelOf(pkg(lastList, "jam")).type());
	}

	@Test
	public void theTypeComesWithAMod() {
		Entry[] entries = copperMaps(5);
		entries[0].tags("type=episode");

		assertEquals(new ModLabels.Label(Kind.MOD, Mod.of("copper"), "episode"), labels(entries).labelOf(pkg(lastList, "c1")));
		assertNull(labels(copperMaps(5)).labelOf(pkg(lastList, "c2")).type());
	}

	@Test
	public void speedmapBeforeMapjamBeforeEpisode() {
		ModLabels labels = labels(
			new Entry("sm228").tags("type=mapjam", "type=mod", "type=speedmap"),
			new Entry("snack3").tags("type=episode", "type=mapjam", "type=mod"));

		assertEquals("speedmap", labels.labelOf(pkg(lastList, "sm228")).type());
		assertEquals("mapjam", labels.labelOf(pkg(lastList, "snack3")).type());
	}

	@Test
	public void otherTypesDontGetALabel() {
		ModLabels labels = labels(
			new Entry("contest").commandline("-game contest").tags("type=contest", "type=mod"),
			new Entry("plain").tags("type=map"));

		assertEquals(Kind.CUSTOM, labels.labelOf(pkg(lastList, "contest")).kind());
		assertSame(ModLabels.Label.NONE, labels.labelOf(pkg(lastList, "plain")));
	}

	@Test
	public void noneForAnEmptyList() {
		assertSame(ModLabels.Label.NONE, ModLabels.none().labelOf(only(new Entry("map").tags("mod=copper"))));
	}

	private List<Requirement> lastList;

	private ModLabels labels(Entry... entries) {
		lastList = parse(entries);
		List<Package> packages = new ArrayList<>();
		for (Requirement r : lastList) {
			packages.add((Package) r);
		}
		return ModLabels.of(packages);
	}

	private static Entry[] copperMaps(int count) {
		Entry[] entries = new Entry[count];
		for (int i = 0; i < count; i++) {
			entries[i] = new Entry("c" + (i + 1)).tags("mod=copper");
		}
		return entries;
	}

	private static List<String> ids(List<Mod> mods) {
		return mods.stream().map(Mod::id).toList();
	}

	private static List<Requirement> parse(Entry... entries) {
		return TestDatabase.parse(Entry.database(entries));
	}

	private static Package only(Entry entry) {
		return (Package) parse(entry).get(0);
	}

	private static Package pkg(List<Requirement> list, String id) {
		return list.stream().filter(r -> r.getId().equals(id)).map(r -> (Package) r).findFirst().orElseThrow();
	}
}
