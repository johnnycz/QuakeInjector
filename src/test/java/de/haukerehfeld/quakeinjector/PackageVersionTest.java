package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.model.PackageVersion;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comparing package versions: numbers by value, a suffix after the plain number.
 */
public class PackageVersionTest {
	@Test
	public void numbersCompareByValue() {
		assertTrue(PackageVersion.compare("1.10", "1.9") > 0);
		assertTrue(PackageVersion.compare("2.0", "1.81") > 0);
		assertTrue(PackageVersion.compare("1032b", "999") > 0);
	}

	@Test
	public void trailingZerosAndMissingPartsAreEqual() {
		assertEquals(0, PackageVersion.compare("1.00", "1.0"));
		assertEquals(0, PackageVersion.compare("1", "1.0"));
	}

	@Test
	public void aSuffixRanksAfterThePlainNumber() {
		assertTrue(PackageVersion.compare("1.1J", "1.1") > 0);
		assertTrue(PackageVersion.compare("1.1J", "1.2") < 0);
	}

	@Test
	public void noVersionIsTheLowest() {
		assertTrue(PackageVersion.compare(null, "0.1") < 0);
		assertTrue(PackageVersion.compare("", "0.1") < 0);
		assertEquals(0, PackageVersion.compare(null, ""));
	}

	@Test
	public void sorts() {
		List<String> versions = new ArrayList<>(List.of("1.20", "1.1J", "1.9", "1.10", "1.1", "1.00"));

		versions.sort(PackageVersion.ORDER);

		assertEquals(List.of("1.00", "1.1", "1.1J", "1.9", "1.10", "1.20"), versions);
	}
}
