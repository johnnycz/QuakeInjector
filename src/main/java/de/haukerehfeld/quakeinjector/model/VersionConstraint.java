package de.haukerehfeld.quakeinjector.model;

/**
 * One part of a version range in the database's {@code depends=} tag, e.g. {@code >=1.30} in
 * {@code ('copper>=1.30')} or {@code <2.2} in {@code ('quoth>=2.0', 'quoth<2.2')}. Versions compare as
 * {@link PackageVersion} does.
 *
 * @param operator one of {@code >=}, {@code >}, {@code <=}, {@code <}, {@code =} ({@code ==} is read as {@code =})
 */
public record VersionConstraint(String operator, String version) {
	public VersionConstraint {
		if (operator.equals("==")) {
			operator = "=";
		}
		if (!operator.equals(">=") && !operator.equals(">") && !operator.equals("<=")
			&& !operator.equals("<") && !operator.equals("=")) {
			throw new IllegalArgumentException("Unknown operator " + operator);
		}
	}

	/** Whether {@code candidate} (null or "" for no version) is in the range. */
	public boolean accepts(String candidate) {
		int c = PackageVersion.compare(candidate, version);
		return switch (operator) {
			case ">=" -> c >= 0;
			case ">" -> c > 0;
			case "<=" -> c <= 0;
			case "<" -> c < 0;
			default -> c == 0;
		};
	}

	@Override
	public String toString() {
		return operator + version;
	}
}
