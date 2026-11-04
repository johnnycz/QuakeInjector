package de.haukerehfeld.quakeinjector.feature.list;

import de.haukerehfeld.quakeinjector.model.VersionConstraint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the value of a {@code depends=} tag, which newer database entries use instead of
 * {@code dependency=}. Two forms:
 * <ul>
 * <li>a tuple of version constraints, written like Python: {@code ('copper>=1.30')},
 *     {@code ('quoth>=2.0', 'quoth<2.2')}, {@code ('copper')} (any version);
 * <li>the SHA-256 of the package needed, 64 hex digits.
 * </ul>
 * Parts that are neither are skipped.
 */
final class DependsTag {
	private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");
	private static final Pattern CONSTRAINT = Pattern.compile("([A-Za-z0-9_.\\-]+)\\s*(>=|<=|==|=|<|>)?\\s*([^\\s,]*)");

	/** One part of the tag. */
	sealed interface Part permits Sha256, ReleaseGroupConstraint {
	}

	/** @param sha256 lower case */
	record Sha256(String sha256) implements Part {
	}

	/** @param constraint null for any version */
	record ReleaseGroupConstraint(String releaseGroupId, VersionConstraint constraint) implements Part {
	}

	private DependsTag() {
	}

	static List<Part> parse(String value) {
		List<Part> parts = new ArrayList<>();
		String inner = value.trim();
		if (inner.startsWith("(") && inner.endsWith(")")) {
			inner = inner.substring(1, inner.length() - 1);
		}
		for (String item : inner.split(",")) {
			String text = item.trim();
			if (text.length() >= 2 && (text.startsWith("'") || text.startsWith("\""))) {
				text = text.substring(1, text.length() - (text.endsWith("'") || text.endsWith("\"") ? 1 : 0));
			}
			text = text.trim();
			if (text.isEmpty()) {
				continue;
			}
			if (SHA256.matcher(text).matches()) {
				parts.add(new Sha256(text.toLowerCase(Locale.ROOT)));
				continue;
			}
			Matcher m = CONSTRAINT.matcher(text);
			if (!m.matches()) {
				System.err.println("Unreadable depends= part, skipped: " + text);
				continue;
			}
			String operator = m.group(2);
			if (operator == null) {
				parts.add(new ReleaseGroupConstraint(m.group(1), null));
			} else if (!m.group(3).isEmpty()) {
				parts.add(new ReleaseGroupConstraint(m.group(1), new VersionConstraint(operator, m.group(3))));
			} else {
				System.err.println("depends= part without a version, skipped: " + text);
			}
		}
		return parts;
	}
}
