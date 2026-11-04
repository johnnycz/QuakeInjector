package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.TestDatabase.Entry;
import de.haukerehfeld.quakeinjector.feature.dbcheck.DatabaseFinding;
import de.haukerehfeld.quakeinjector.feature.dbcheck.PackageDatabaseCheckService;
import de.haukerehfeld.quakeinjector.guimodel.InstallQueueViewModel;
import de.haukerehfeld.quakeinjector.guimodel.InstallQueueViewModel.JobVm;
import de.haukerehfeld.quakeinjector.model.Configuration;
import de.haukerehfeld.quakeinjector.model.RequirementList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The database check as run at startup: the report in the log and in the report file, a row in the
 * install queue panel, and the DatabaseCheck setting that turns it on.
 */
public class PackageDatabaseCheckServiceTest {
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-02T14:30:00Z"), ZoneOffset.UTC);

	@TempDir
	Path tmp;

	private final InstallQueueViewModel jobs = new InstallQueueViewModel();
	private final ByteArrayOutputStream logBytes = new ByteArrayOutputStream();
	private Path reportFile;

	@BeforeEach
	public void setUp() {
		reportFile = tmp.resolve("database-check.txt");
	}

	private PackageDatabaseCheckService service(File file) {
		return new PackageDatabaseCheckService(jobs, new PrintStream(logBytes, true, StandardCharsets.UTF_8), file, CLOCK);
	}

	@Test
	public void reportHasASummaryAndASectionPerKindInTheOrderOfTheKinds() throws Exception {
		RequirementList packages = packages(
			new Entry("a").extract("{base}/id1/").dependencies("missing").files("maps/a.bsp"),
			new Entry("b").extract("{base}/b/").commandline("-game b").startmaps("b1", "b2").files("b.bsp", "maps/b1.bsp"));

		List<DatabaseFinding> findings = service(reportFile.toFile()).run(packages);

		String expected = String.join("\n",
			"Database check, 2026-11-02 14:30, 2 packages",
			"  Map outside a maps folder: 1",
			"  Command line and game directory don't match: 0",
			"  Start map missing or unclear: 1",
			"  Path outside the Quake directory: 0",
			"  Prerequisite not in the database: 1",
			"  Missing mod= tag: 0",
			"  Mod directory without dependency: 0",
			"  Total: 3",
			"",
			"== Map outside a maps folder ==",
			DatabaseFinding.Kind.MAP_LOCATION.explanation(),
			"",
			"b: b/b.bsp is not in <game dir>/maps/ and cannot be loaded",
			"",
			"== Command line and game directory don't match ==",
			DatabaseFinding.Kind.GAME_DIR.explanation(),
			"",
			"none found",
			"",
			"== Start map missing or unclear ==",
			DatabaseFinding.Kind.START_MAP.explanation(),
			"",
			"b: start map b2 has no maps/b2.bsp in the package or its prerequisites, dropped (closest map: b1)",
			"",
			"== Path outside the Quake directory ==",
			DatabaseFinding.Kind.UNSAFE_PATH.explanation(),
			"",
			"none found",
			"",
			"== Prerequisite not in the database ==",
			DatabaseFinding.Kind.MISSING_PREREQUISITE.explanation(),
			"",
			"a: prerequisite missing is not in the package database",
			"",
			"== Missing mod= tag ==",
			DatabaseFinding.Kind.MISSING_MOD_TAG.explanation(),
			"",
			"none found",
			"",
			"== Mod directory without dependency ==",
			DatabaseFinding.Kind.UNDECLARED_MOD_DEPENDENCY.explanation(),
			"",
			"none found",
			"");
		assertEquals(3, findings.size());
		assertEquals(expected, log());
		assertEquals(expected, Files.readString(reportFile, StandardCharsets.UTF_8));
		JobVm job = onlyJob();
		assertEquals("Checking package database", job.getDescription());
		assertTrue(job.isFinished());
		assertEquals("3 errors in 2 packages, see database-check.txt", job.getFinishedMessage());
	}

	@Test
	public void withinASectionTheOrderOfThePackageList() {
		RequirementList packages = packages(
			new Entry("z").extract("{base}/id1/").dependencies("x").files("maps/z.bsp"),
			new Entry("a").extract("{base}/id1/").dependencies("y").files("maps/a.bsp"));

		service(reportFile.toFile()).run(packages);

		String log = log();
		assertTrue(log.indexOf("z: prerequisite x") < log.indexOf("a: prerequisite y"), log);
	}

	@Test
	public void noErrors() throws Exception {
		RequirementList packages = packages(new Entry("b").extract("{base}/b/").commandline("-game b").files("maps/b.bsp"));

		assertEquals(List.of(), service(reportFile.toFile()).run(packages));

		assertTrue(log().contains("  Total: 0\n"), log());
		assertEquals(DatabaseFinding.Kind.values().length, log().split("none found", -1).length - 1,
			"every section says none found");
		assertEquals(log(), Files.readString(reportFile, StandardCharsets.UTF_8));
		assertEquals("No errors in 1 packages, see database-check.txt", onlyJob().getFinishedMessage());
	}

	@Test
	public void theReportFileIsOverwritten() throws Exception {
		Files.writeString(reportFile, "an old report that is much longer than nothing ".repeat(100));

		service(reportFile.toFile()).run(packages(new Entry("b").extract("{base}/b/").commandline("-game b").files("maps/b.bsp")));

		assertEquals(log(), Files.readString(reportFile, StandardCharsets.UTF_8));
	}

	@Test
	public void aReportFileThatCantBeWrittenIsLoggedAndTheReportStillInTheLog() {
		// a directory can't be written as a file
		service(tmp.toFile()).run(packages(new Entry("a").extract("{base}/id1/").dependencies("missing").files("maps/a.bsp")));

		assertTrue(log().startsWith("Database check, 2026-11-02 14:30, 1 packages\n"), log());
		assertTrue(log().contains("a: prerequisite missing is not in the package database\n"), log());
		assertTrue(log().contains("Database check: writing " + tmp.toFile() + " failed: "), log());
		assertEquals("1 errors in 1 packages (report file not written)", onlyJob().getFinishedMessage());
	}

	@Test
	public void settingIsOffByDefault() {
		Configuration config = new Configuration(tmp.resolve("missing.properties").toFile());

		assertEquals(0, config.DatabaseCheck.get());
		assertFalse(config.DatabaseCheck.isOn());
	}

	@Test
	public void settingFromTheSettingsFile() throws Exception {
		assertTrue(configWith("DatabaseCheck=1").DatabaseCheck.isOn());
		assertTrue(configWith("DatabaseCheck=2").DatabaseCheck.isOn(), "anything but 0 turns it on");
		assertFalse(configWith("DatabaseCheck=0").DatabaseCheck.isOn());
		assertFalse(configWith("DatabaseCheck=yes").DatabaseCheck.isOn(), "not a number: the default");
	}

	private Configuration configWith(String line) throws Exception {
		Path file = Files.createTempFile(tmp, "config", ".properties");
		Files.writeString(file, line + "\n");
		return new Configuration(file.toFile());
	}

	private static RequirementList packages(Entry... entries) {
		return new RequirementList(TestDatabase.parse(Entry.database(entries)));
	}

	private JobVm onlyJob() {
		assertEquals(1, jobs.jobs.size(), "one row in the job list");
		return jobs.jobs.get(0);
	}

	private String log() {
		return logBytes.toString(StandardCharsets.UTF_8);
	}
}
