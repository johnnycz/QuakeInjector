package de.haukerehfeld.quakeinjector.feature.dbcheck;

import de.haukerehfeld.quakeinjector.model.JobTracker;
import de.haukerehfeld.quakeinjector.model.JobTrackerProvider;
import de.haukerehfeld.quakeinjector.model.Package;
import de.haukerehfeld.quakeinjector.model.Requirement;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Runs {@link PackageDatabaseCheck} on the loaded package list, with a row in the install queue
 * panel. The report ({@link DatabaseCheckReport}) goes to the log and to the report file, which each
 * check overwrites.
 */
public class PackageDatabaseCheckService {
	static final String DESCRIPTION = "Checking package database";

	private final JobTrackerProvider jobs;
	private final PrintStream log;
	private final File reportFile;
	private final Clock clock;

	/**
	 * @param reportFile where the report is written, e.g. {@code database-check.txt}
	 */
	public PackageDatabaseCheckService(JobTrackerProvider jobs, File reportFile) {
		this(jobs, System.err, reportFile, Clock.systemDefaultZone());
	}

	/**
	 * @param log where the report is written too
	 * @param clock gives the date in the report
	 */
	public PackageDatabaseCheckService(JobTrackerProvider jobs, PrintStream log, File reportFile, Clock clock) {
		this.jobs = jobs;
		this.log = log;
		this.reportFile = reportFile;
		this.clock = clock;
	}

	/**
	 * Check the package list. Call on the UI thread, where the list is replaced; the check only goes
	 * through the file lists in memory and the report is small, so it is quick. If the report file
	 * can't be written, the error is logged and the row says so; the report is still in the log.
	 *
	 * @return the errors found
	 */
	public List<DatabaseFinding> run(Iterable<? extends Requirement> requirements) {
		JobTracker job = jobs.addJob(DESCRIPTION, () -> { });
		List<DatabaseFinding> findings = PackageDatabaseCheck.check(requirements);
		int checked = 0;
		for (Requirement r : requirements) {
			if (r instanceof Package) {
				checked++;
			}
		}

		String report = DatabaseCheckReport.format(findings, checked, LocalDateTime.now(clock));
		log.print(report);
		log.flush();
		String fileNote;
		try {
			Files.writeString(reportFile.toPath(), report, StandardCharsets.UTF_8);
			fileNote = ", see " + reportFile.getName();
		} catch (IOException e) {
			log.println("Database check: writing " + reportFile + " failed: " + e);
			fileNote = " (report file not written)";
		}

		job.finish((findings.isEmpty()
			? "No errors in " + checked + " packages"
			: findings.size() + " errors in " + checked + " packages") + fileNote);
		return findings;
	}
}
