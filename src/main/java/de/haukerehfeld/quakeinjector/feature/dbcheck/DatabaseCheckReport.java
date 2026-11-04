package de.haukerehfeld.quakeinjector.feature.dbcheck;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The text of the database check's report: a summary (date, packages checked, findings per kind), then
 * one section per {@link DatabaseFinding.Kind} in the enum's order, each with its title, explanation
 * and one line per finding ({@code package id: message}) in the order of the package list. A kind
 * without findings says "none found". Lines end with "\n".
 */
final class DatabaseCheckReport {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	private DatabaseCheckReport() {
	}

	/**
	 * @param findings in the order of the package list
	 * @param packagesChecked how many packages were checked
	 * @param when when the check ran
	 */
	static String format(List<DatabaseFinding> findings, int packagesChecked, LocalDateTime when) {
		Map<DatabaseFinding.Kind, List<DatabaseFinding>> byKind = new EnumMap<>(DatabaseFinding.Kind.class);
		for (DatabaseFinding.Kind kind : DatabaseFinding.Kind.values()) {
			byKind.put(kind, new ArrayList<>());
		}
		for (DatabaseFinding finding : findings) {
			byKind.get(finding.kind()).add(finding);
		}

		StringBuilder report = new StringBuilder();
		report.append("Database check, ").append(DATE.format(when)).append(", ")
			.append(packagesChecked).append(" packages\n");
		for (Map.Entry<DatabaseFinding.Kind, List<DatabaseFinding>> e : byKind.entrySet()) {
			report.append("  ").append(e.getKey().title()).append(": ").append(e.getValue().size()).append('\n');
		}
		report.append("  Total: ").append(findings.size()).append('\n');

		for (Map.Entry<DatabaseFinding.Kind, List<DatabaseFinding>> e : byKind.entrySet()) {
			report.append('\n')
				.append("== ").append(e.getKey().title()).append(" ==\n")
				.append(e.getKey().explanation()).append("\n\n");
			if (e.getValue().isEmpty()) {
				report.append("none found\n");
			}
			for (DatabaseFinding finding : e.getValue()) {
				report.append(finding.packageId()).append(": ").append(finding.message()).append('\n');
			}
		}
		return report.toString();
	}
}
