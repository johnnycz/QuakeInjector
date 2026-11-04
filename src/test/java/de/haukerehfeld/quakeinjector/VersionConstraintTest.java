package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.model.VersionConstraint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The version constraints of the depends= tag.
 */
public class VersionConstraintTest {
	@Test
	public void operators() {
		assertTrue(new VersionConstraint(">=", "1.30").accepts("1.30"));
		assertTrue(new VersionConstraint(">=", "1.30").accepts("1.81"));
		assertFalse(new VersionConstraint(">=", "1.30").accepts("1.20"));
		assertTrue(new VersionConstraint(">", "1.30").accepts("1.31"));
		assertFalse(new VersionConstraint(">", "1.30").accepts("1.30"));
		assertTrue(new VersionConstraint("<", "2.2").accepts("2.1"));
		assertFalse(new VersionConstraint("<", "2.2").accepts("2.2"));
		assertTrue(new VersionConstraint("<=", "2.2").accepts("2.2"));
		assertTrue(new VersionConstraint("=", "1.2").accepts("1.2"));
		assertFalse(new VersionConstraint("=", "1.2").accepts("1.20"), "1.20 is twenty, not two");
		assertTrue(new VersionConstraint("==", "1.2").accepts("1.2"), "== is =");
	}

	@Test
	public void versionsCompareByValue() {
		assertTrue(new VersionConstraint(">=", "1.9").accepts("1.10"));
		assertFalse(new VersionConstraint(">=", "1.9").accepts(null), "no version is the lowest");
	}

	@Test
	public void unknownOperatorsAreRefused() {
		assertThrows(IllegalArgumentException.class, () -> new VersionConstraint("~", "1.0"));
	}

	@Test
	public void text() {
		assertEquals(">=1.30", new VersionConstraint(">=", "1.30").toString());
	}
}
