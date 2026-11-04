package de.haukerehfeld.quakeinjector.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compares the versions of packages ({@code version=} or the version in {@code provides=}): split at
 * dots, the numbers compared as numbers ({@code 1.10 > 1.9}, {@code 1.00 = 1.0}); a suffix after a
 * number ranks after the plain number ({@code 1.1J > 1.1}). A missing version is the lowest.
 */
public final class PackageVersion {
	public static final Comparator<String> ORDER = PackageVersion::compare;

	private static final Pattern PART = Pattern.compile("(\\d+)([^\\d.]*)");

	private PackageVersion() {
	}

	public static int compare(String a, String b) {
		List<Part> pa = parts(a);
		List<Part> pb = parts(b);
		for (int i = 0; i < Math.max(pa.size(), pb.size()); i++) {
			Part x = i < pa.size() ? pa.get(i) : Part.ZERO;
			Part y = i < pb.size() ? pb.get(i) : Part.ZERO;
			int c = x.number.compareTo(y.number);
			if (c == 0) {
				c = x.suffix.compareTo(y.suffix);
			}
			if (c != 0) {
				return c;
			}
		}
		return 0;
	}

	private record Part(java.math.BigInteger number, String suffix) {
		static final Part ZERO = new Part(java.math.BigInteger.ZERO, "");
	}

	private static List<Part> parts(String version) {
		List<Part> parts = new ArrayList<>();
		if (version == null) {
			return parts;
		}
		Matcher m = PART.matcher(version);
		while (m.find()) {
			parts.add(new Part(new java.math.BigInteger(m.group(1)), m.group(2)));
		}
		return parts;
	}
}
