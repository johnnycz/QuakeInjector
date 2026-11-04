package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.TestDatabase.Entry;
import de.haukerehfeld.quakeinjector.model.MissingPrerequisites;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.PackageRelease;
import de.haukerehfeld.quakeinjector.model.ReleaseGroupRequirement;
import de.haukerehfeld.quakeinjector.model.Requirement;
import de.haukerehfeld.quakeinjector.model.UnavailableRequirement;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Prerequisites on a release group ({@code provides='<releaseGroupId>=<version>'}), from the database
 * as the parser reads it: which package a {@code dependency=} or {@code depends=} resolves to, which one
 * is installed, and when it counts as installed.
 */
public class ReleaseGroupRequirementTest {

	// --- reading the tags ---

	@Test
	public void readsProvidesMainAndPatch() {
		List<Requirement> list = parse(
			new Entry("drake2021").tags("provides='drake=2.0'", "current_main_group_package=yes", "patch=yes"),
			new Entry("other").tags("provides=x", "patch=no"));

		assertEquals(new PackageRelease(List.of(new PackageRelease.Provides("drake", "2.0")), true, true),
			pkg(list, "drake2021").getRelease());
		assertEquals(new PackageRelease(List.of(new PackageRelease.Provides("x", "")), false, false),
			pkg(list, "other").getRelease(), "quotes and version are optional");
	}

	@Test
	public void withoutTagsNothingIsProvided() {
		assertEquals(PackageRelease.NONE, pkg(parse(new Entry("a")), "a").getRelease());
	}

	// --- resolving dependency= ---

	@Test
	public void aDependencyIsAFilenameIdNotAReleaseGroupId() {
		List<Requirement> list = parse(
			new Entry("sludge").dependencies("drake"),
			new Entry("drake2021").tags("provides='drake=2.0'", "current_main_group_package=yes"),
			new Entry("drake2011").tags("provides='drake=1.0'"));

		Requirement drake = pkg(list, "sludge").getRequirements().get(0);

		assertInstanceOf(UnavailableRequirement.class, drake, "no package has the filenameId drake");
		assertEquals("drake", drake.getId());
	}

	@Test
	public void aDependencyOnTheFirstReleaseInstallsTheMainPackageOfItsGroup() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("quoth"),
			new Entry("quoth").tags("provides='quoth=2.1'"),
			new Entry("quoth2pt2full").tags("provides='quoth=2.2'", "current_main_group_package=yes"));
		ReleaseGroupRequirement quoth = provided(pkg(list, "map"));

		assertEquals("quoth", quoth.getId());
		assertSame(pkg(list, "quoth2pt2full"), quoth.getChosen(), "2.2 is newer than the package named");
		assertEquals("quoth (or quoth 2.1 or newer, quoth2pt2full)", quoth.describe());
	}

	@Test
	public void aReleaseGroup() {
		List<Requirement> list = parse(
			new Entry("sludge").tags("depends=('drake')"),
			new Entry("drake2021").tags("provides='drake=2.0'", "current_main_group_package=yes"),
			new Entry("drake2011").tags("provides='drake=1.0'"));

		ReleaseGroupRequirement drake = provided(pkg(list, "sludge"));

		assertEquals("drake", drake.getId());
		assertEquals("drake", drake.getReleaseGroupId());
		assertSame(pkg(list, "drake2021"), drake.getChosen());
		assertEquals(List.of(), pkg(list, "sludge").getUnavailableRequirements(), "it can be installed");

		assertFalse(drake.isInstalled());
		pkg(list, "drake2011").setInstalled(true);
		assertTrue(drake.isInstalled(), "any version of the group counts");
	}

	@Test
	public void withoutAMainPackageTheHighestVersionThatIsNoPatch() {
		List<Requirement> list = parse(
			new Entry("map").tags("depends=('x')"),
			new Entry("x1").tags("provides='x=1.0'"),
			new Entry("x2").tags("provides='x=1.10'", "patch=yes"),
			new Entry("x3").tags("provides='x=1.9'"));

		assertSame(pkg(list, "x3"), provided(pkg(list, "map")).getChosen());
	}

	@Test
	public void withOnlyPatchesTheHighestVersion() {
		List<Requirement> list = parse(
			new Entry("map").tags("depends=('x')"),
			new Entry("x1").tags("provides='x=1.0'", "patch=yes"),
			new Entry("x2").tags("provides='x=2.0'", "patch=yes"));

		assertSame(pkg(list, "x2"), provided(pkg(list, "map")).getChosen());
	}

	@Test
	public void aPackageInTheSameGroupGetsTheExactPackage() {
		List<Requirement> list = parse(
			new Entry("quoth").tags("provides='quoth=2.1'"),
			new Entry("quoth2pt2full").tags("provides='quoth=2.2'", "current_main_group_package=yes"),
			new Entry("quoth2pt2patch").dependencies("quoth").tags("provides='quoth=2.2'", "patch=yes"),
			new Entry("fort_driant").tags("provides='fort_driant=1.0'"),
			new Entry("fort_driant-fullvis").dependencies("fort_driant")
				.tags("provides='fort_driant=2.0'", "current_main_group_package=yes"));

		assertEquals(List.of(pkg(list, "quoth")), pkg(list, "quoth2pt2patch").getRequirements(), "a patch on its base");
		assertEquals(List.of(pkg(list, "fort_driant")), pkg(list, "fort_driant-fullvis").getRequirements(),
			"not itself, although it is the main package");
	}

	@Test
	public void aPackageInNoReleaseGroupStaysExact() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("base"),
			new Entry("base"));

		assertEquals(List.of(pkg(list, "base")), pkg(list, "map").getRequirements());
	}

	// --- an older version named by its filenameId ---

	/** Copper as in the database: 1.15, 1.19 and 1.30 (the main package), and a map needing 1.19. */
	private static List<Requirement> copper() {
		return parse(
			new Entry("map").dependencies("copper_v1_19"),
			new Entry("copper_v1_19").tags("provides='copper=1.19'"),
			new Entry("copper_v1_15").tags("provides='copper=1.15'"),
			new Entry("copper_v1_30").tags("provides='copper=1.30'", "current_main_group_package=yes"));
	}

	@Test
	public void anOlderVersionNamedByItsFilenameIdIsSatisfiedByANewerVersionToo() {
		List<Requirement> list = copper();
		ReleaseGroupRequirement copper = provided(pkg(list, "map"));

		assertEquals("copper_v1_19", copper.getId());
		assertEquals("copper", copper.getReleaseGroupId());
		assertSame(pkg(list, "copper_v1_30"), copper.getChosen(), "without any Copper, the newer main package is installed");
		assertEquals(List.of(pkg(list, "copper_v1_30")), pkg(list, "map").getRequirementsToInstall());
		assertEquals("copper_v1_19 (or copper 1.19 or newer, copper_v1_30)", copper.describe());

		pkg(list, "copper_v1_15").setInstalled(true);
		assertFalse(copper.isInstalled(), "an older version doesn't count");

		pkg(list, "copper_v1_30").setInstalled(true);
		assertTrue(copper.isInstalled(), "a newer version counts");
		assertEquals(List.of(), pkg(list, "map").getRequirementsToInstall(), "nothing installed over 1.30");
	}

	@Test
	public void theNamedVersionIsInstalledWhenTheMainPackageIsOlder() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("copper_v1_30"),
			new Entry("copper_v1_20").tags("provides='copper=1.20'", "current_main_group_package=yes"),
			new Entry("copper_v1_30").tags("provides='copper=1.30'"));
		ReleaseGroupRequirement copper = provided(pkg(list, "map"));

		assertSame(pkg(list, "copper_v1_30"), copper.getChosen());
		assertEquals("copper_v1_30 (or copper 1.30 or newer)", copper.describe());
	}

	@Test
	public void aChosenPatchCountsWhenInstalled() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("x1"),
			new Entry("x1").tags("provides='x=1.0'"),
			new Entry("x2patch").tags("provides='x=2.0'", "patch=yes", "current_main_group_package=yes"));
		ReleaseGroupRequirement x = provided(pkg(list, "map"));

		assertSame(pkg(list, "x2patch"), x.getChosen(), "the main package, although it is a patch");

		pkg(list, "x2patch").setInstalled(true);
		assertTrue(x.isInstalled(), "what was installed for it counts");
	}

	@Test
	public void theVersionAskedForItselfCounts() {
		List<Requirement> list = copper();

		pkg(list, "copper_v1_19").setInstalled(true);

		assertTrue(provided(pkg(list, "map")).isInstalled());
	}

	@Test
	public void dependentsShareTheRequirement() {
		List<Requirement> list = parse(
			new Entry("a").tags("depends=('x')"),
			new Entry("b").tags("depends=('x')"),
			new Entry("c").dependencies("x1"),
			new Entry("d").dependencies("x1"),
			new Entry("x1").tags("provides='x=1.0'"));

		assertSame(provided(pkg(list, "a")), provided(pkg(list, "b")));
		assertSame(provided(pkg(list, "c")), provided(pkg(list, "d")));
	}

	// --- installed ---

	@Test
	public void installedWhenAnyProviderThatIsNoPatchIs() {
		List<Requirement> list = parse(
			new Entry("map").tags("depends=('quoth')"),
			new Entry("quoth").tags("provides='quoth=2.1'"),
			new Entry("quoth2pt2full").tags("provides='quoth=2.2'", "current_main_group_package=yes"),
			new Entry("quoth2pt2patch").tags("provides='quoth=2.2'", "patch=yes"));
		Package map = pkg(list, "map");
		ReleaseGroupRequirement quoth = provided(map);

		assertFalse(quoth.isInstalled());
		assertEquals(List.of(quoth), map.getUnmetRequirements(), "Play reports it");
		assertEquals(List.of(pkg(list, "quoth2pt2full")), map.getRequirementsToInstall(), "the chosen one is installed");

		pkg(list, "quoth2pt2patch").setInstalled(true);
		assertFalse(quoth.isInstalled(), "a patch alone doesn't count");

		pkg(list, "quoth").setInstalled(true);
		assertTrue(quoth.isInstalled(), "the older version counts");
		assertEquals(List.of(), map.getUnmetRequirements());
		assertEquals(List.of(), map.getRequirementsToInstall(), "nothing installed over it");
	}

	@Test
	public void withOnlyPatchesAnInstalledPatchCounts() {
		List<Requirement> list = parse(
			new Entry("map").tags("depends=('x')"),
			new Entry("x1").tags("provides='x=1.0'", "patch=yes"));

		pkg(list, "x1").setInstalled(true);

		assertTrue(provided(pkg(list, "map")).isInstalled());
	}

	@Test
	public void setInstalledIsIgnored() {
		List<Requirement> list = parse(new Entry("map").tags("depends=('x')"), new Entry("x1").tags("provides='x=1.0'"));
		ReleaseGroupRequirement x = provided(pkg(list, "map"));

		x.setInstalled(true);

		assertFalse(x.isInstalled());
	}

	@Test
	public void messagesNameTheChosenProvider() {
		List<Requirement> list = parse(
			new Entry("sludge").tags("depends=('drake')"),
			new Entry("drake2021").tags("provides='drake=2.0'", "current_main_group_package=yes"));

		assertEquals("- drake (drake2021)", MissingPrerequisites.describe(pkg(list, "sludge").getUnmetRequirements()));
	}

	// --- a patch named by its filenameId ---

	/** AD as in the database: 1.70, its patch 1.71 (needing 1.70), 1.81 (the main package), and a map needing the patch. */
	private static List<Requirement> ad() {
		return parse(
			new Entry("map").dependencies("ad_v1_70patch1"),
			new Entry("ad_v1_70final").tags("provides='ad=1.70'"),
			new Entry("ad_v1_70patch1").dependencies("ad_v1_70final").tags("provides='ad=1.71'", "patch=yes"),
			new Entry("ad_v1_80p1final").tags("provides='ad=1.81'", "current_main_group_package=yes"));
	}

	@Test
	public void aPatchNamedByItsFilenameIdIsSatisfiedByANewerVersionToo() {
		List<Requirement> list = ad();
		ReleaseGroupRequirement patch = provided(pkg(list, "map"));

		assertEquals("ad_v1_70patch1", patch.getId());
		assertEquals("ad", patch.getReleaseGroupId());
		assertSame(pkg(list, "ad_v1_80p1final"), patch.getChosen(), "installing it installs the newer main package");

		assertFalse(patch.isInstalled());
		assertEquals(List.of(pkg(list, "ad_v1_80p1final")), pkg(list, "map").getRequirementsToInstall());

		pkg(list, "ad_v1_70final").setInstalled(true);
		assertFalse(patch.isInstalled(), "1.70 is older than the patch");

		pkg(list, "ad_v1_80p1final").setInstalled(true);
		assertTrue(patch.isInstalled(), "1.81 is newer");
		assertEquals(List.of(), pkg(list, "map").getRequirementsToInstall(), "nothing installed over 1.81");
		assertEquals(List.of(), pkg(list, "map").getUnmetRequirements());
	}

	@Test
	public void aPatchIsInstalledWhenNoNewerFullVersionExists() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("ad_v1_70patch1"),
			new Entry("ad_v1_70final").tags("provides='ad=1.70'", "current_main_group_package=yes"),
			new Entry("ad_v1_70patch1").dependencies("ad_v1_70final").tags("provides='ad=1.71'", "patch=yes"));
		ReleaseGroupRequirement patch = provided(pkg(list, "map"));

		assertSame(pkg(list, "ad_v1_70patch1"), patch.getChosen(), "the main package 1.70 is older than the patch");
		assertEquals(List.of(pkg(list, "ad_v1_70final")), pkg(list, "ad_v1_70patch1").getRequirements(),
			"which brings its base along");
	}

	@Test
	public void theInstalledPatchItselfCounts() {
		List<Requirement> list = ad();

		pkg(list, "ad_v1_70patch1").setInstalled(true);

		assertTrue(provided(pkg(list, "map")).isInstalled());
	}

	@Test
	public void aPatchMessageNamesTheVersion() {
		assertEquals("- ad_v1_70patch1 (or ad 1.71 or newer, ad_v1_80p1final)",
			MissingPrerequisites.describe(pkg(ad(), "map").getUnmetRequirements()));
	}

	@Test
	public void aPatchOnAPatchOfItsOwnGroupStaysExact() {
		List<Requirement> list = parse(
			new Entry("ad_v1_70patch1").tags("provides='ad=1.71'", "patch=yes"),
			new Entry("ad_v1_72patch").dependencies("ad_v1_70patch1").tags("provides='ad=1.72'", "patch=yes"));

		assertEquals(List.of(pkg(list, "ad_v1_70patch1")), pkg(list, "ad_v1_72patch").getRequirements());
	}

	@Test
	public void aPatchProvidingNothingStaysExact() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("fix"),
			new Entry("fix").tags("patch=yes"));

		assertEquals(List.of(pkg(list, "fix")), pkg(list, "map").getRequirements());
	}

	// --- depends= (newer entries, without dependency=) ---

	private static final String BASE_SHA = "a".repeat(64);

	/** Copper 1.20 and 1.30 (the main package), and a map with this depends= tag. */
	private static List<Requirement> copperWith(String depends) {
		return parse(
			new Entry("map").tags("depends=" + depends),
			new Entry("copper_v1_20").tags("provides='copper=1.20'"),
			new Entry("copper_v1_30").tags("provides='copper=1.30'", "current_main_group_package=yes"));
	}

	@Test
	public void dependsWithAMinimumVersion() {
		List<Requirement> list = copperWith("('copper>=1.30')");
		ReleaseGroupRequirement copper = provided(pkg(list, "map"));

		assertEquals("copper>=1.30", copper.getId());
		assertEquals("copper", copper.getReleaseGroupId());
		assertSame(pkg(list, "copper_v1_30"), copper.getChosen());
		assertEquals("copper>=1.30 (copper_v1_30)", copper.describe());

		pkg(list, "copper_v1_20").setInstalled(true);
		assertFalse(copper.isInstalled(), "1.20 is too old");
		pkg(list, "copper_v1_30").setInstalled(true);
		assertTrue(copper.isInstalled());
	}

	@Test
	public void dependsWithAnUpperBoundChoosesTheHighestVersionInTheRange() {
		List<Requirement> list = parse(
			new Entry("map").tags("depends=('quoth>=2.0', 'quoth<2.2')"),
			new Entry("quoth").tags("provides='quoth=2.1'"),
			new Entry("quoth2pt2full").tags("provides='quoth=2.2'", "current_main_group_package=yes"));
		ReleaseGroupRequirement quoth = provided(pkg(list, "map"));

		assertEquals("quoth>=2.0,<2.2", quoth.getId());
		assertSame(pkg(list, "quoth"), quoth.getChosen(), "the main package 2.2 is outside the range");
	}

	@Test
	public void dependsOnAnExactVersion() {
		List<Requirement> list = copperWith("('copper=1.20')");
		ReleaseGroupRequirement copper = provided(pkg(list, "map"));

		assertSame(pkg(list, "copper_v1_20"), copper.getChosen(), "the main package 1.30 is outside the range");
		pkg(list, "copper_v1_30").setInstalled(true);
		assertFalse(copper.isInstalled(), "1.30 is outside the range");
		pkg(list, "copper_v1_20").setInstalled(true);
		assertTrue(copper.isInstalled());
	}

	@Test
	public void dependsOnAnyVersion() {
		List<Requirement> list = copperWith("('copper')");
		ReleaseGroupRequirement copper = provided(pkg(list, "map"));

		assertEquals("copper", copper.getId());
		assertSame(pkg(list, "copper_v1_30"), copper.getChosen());
		pkg(list, "copper_v1_20").setInstalled(true);
		assertTrue(copper.isInstalled(), "the older version counts too");
	}

	@Test
	public void dependsOnAPackageBySha256() {
		List<Requirement> list = parse(
			new Entry("map").tags("depends=" + BASE_SHA),
			new Entry("base").sha256(BASE_SHA));

		assertEquals(List.of(pkg(list, "base")), pkg(list, "map").getRequirements());
	}

	@Test
	public void dependsOnAnUnknownSha256() {
		Requirement r = pkg(parse(new Entry("map").tags("depends=" + BASE_SHA)), "map").getRequirements().get(0);

		assertInstanceOf(UnavailableRequirement.class, r);
		assertEquals(BASE_SHA, r.getId());
	}

	@Test
	public void dependsOnAReleaseGroupNobodyIsIn() {
		List<Requirement> list = parse(
			new Entry("map").tags("depends=('alk=1.2')", "depends=('nehahra')", "depends=('hipnotic')"),
			new Entry("nehahra"),
			new Entry("own").tags("provides='own=1.0'", "depends=('own')"));
		List<Requirement> requirements = pkg(list, "map").getRequirements();

		assertEquals(3, requirements.size());
		for (Requirement r : requirements) {
			assertInstanceOf(UnavailableRequirement.class, r, "a depends= name is never a filenameId: " + r.getId());
		}
		assertEquals(List.of("alk=1.2", "nehahra", "hipnotic"), requirements.stream().map(Requirement::getId).toList());
		assertInstanceOf(UnavailableRequirement.class, pkg(list, "own").getRequirements().get(0),
			"its own group doesn't count");
	}

	@Test
	public void dependsWithNoProviderInTheRange() {
		Requirement r = pkg(copperWith("('copper>=2.0')"), "map").getRequirements().get(0);

		assertInstanceOf(UnavailableRequirement.class, r);
		assertEquals("copper>=2.0", r.getId());
	}

	@Test
	public void dependencyWinsOverDepends() {
		List<Requirement> list = parse(
			new Entry("map").dependencies("copper_v1_20").tags("depends=('copper>=1.30')"),
			new Entry("copper_v1_20").tags("provides='copper=1.20'"),
			new Entry("copper_v1_30").tags("provides='copper=1.30'"));

		assertEquals("copper_v1_20", provided(pkg(list, "map")).getId());
	}

	@Test
	public void aPackageInItsOwnRangeIsntItsOwnPrerequisite() {
		List<Requirement> list = parse(
			new Entry("quoth").tags("provides='quoth=2.1'"),
			new Entry("quoth2pt2patch").tags("provides='quoth=2.2'", "patch=yes", "depends=('quoth>=2.0', 'quoth<2.2')"));

		ReleaseGroupRequirement quoth = provided(pkg(list, "quoth2pt2patch"));

		assertSame(pkg(list, "quoth"), quoth.getChosen());
		pkg(list, "quoth2pt2patch").setInstalled(true);
		assertFalse(quoth.isInstalled(), "the package itself doesn't satisfy its prerequisite");
		pkg(list, "quoth").setInstalled(true);
		assertTrue(quoth.isInstalled());
	}

	@Test
	public void needsAProvider() {
		assertThrows(IllegalArgumentException.class, () -> new ReleaseGroupRequirement("x", List.of()));
	}

	private static List<Requirement> parse(Entry... entries) {
		return TestDatabase.parse(Entry.database(entries));
	}

	private static Package pkg(List<Requirement> list, String id) {
		return list.stream().filter(r -> r.getId().equals(id)).map(r -> (Package) r).findFirst().orElseThrow();
	}

	private static ReleaseGroupRequirement provided(Package pkg) {
		assertEquals(1, pkg.getRequirements().size());
		return assertInstanceOf(ReleaseGroupRequirement.class, pkg.getRequirements().get(0));
	}
}
