package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.guimodel.ModBadge;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Mod column's value (type and mod): sort order, the text the filter matches, the tooltip.
 */
public class ModBadgeTest {
	private static ModBadge mod(String shortName, String fullName, String type) {
		return new ModBadge(ModBadge.Kind.MOD, shortName.toLowerCase(), shortName, fullName, type);
	}

	private static ModBadge typeOnly(String type) {
		return new ModBadge(ModBadge.Kind.NONE, null, "", "", type);
	}

	private static ModBadge custom(String type) {
		return new ModBadge(ModBadge.Kind.CUSTOM, null, "custom", ModBadge.CUSTOM.fullName(), type);
	}

	@Test
	public void sortsByModThenTypeWithTypeOnlyAfterModsAndNothingLast() {
		ModBadge ad = mod("AD", "Arcane Dimensions", null);
		ModBadge adEpisode = mod("AD", "Arcane Dimensions", "episode");
		ModBadge copper = mod("Copper", "Copper", null);
		ModBadge customJam = custom("mapjam");
		ModBadge episode = typeOnly("episode");
		ModBadge speedmap = typeOnly("speedmap");
		List<ModBadge> badges = new ArrayList<>(List.of(ModBadge.NONE, speedmap, customJam, episode, copper, adEpisode, ad));

		badges.sort(null);

		assertEquals(List.of(ad, adEpisode, copper, customJam, episode, speedmap, ModBadge.NONE), badges);
	}

	@Test
	public void typesHaveShortNames() {
		assertEquals("ep", typeOnly("episode").typeShortName());
		assertEquals("jam", typeOnly("mapjam").typeShortName());
		assertEquals("sm", typeOnly("speedmap").typeShortName());
		assertEquals("", ModBadge.NONE.typeShortName());
	}

	@Test
	public void theFilterTextHasBothParts() {
		String text = mod("AD", "Arcane Dimensions", "episode").toString();

		assertTrue(text.contains("ep") && text.contains("Episode") && text.contains("AD Arcane Dimensions"), text);
		assertEquals("AD Arcane Dimensions", mod("AD", "Arcane Dimensions", null).toString());
		assertTrue(ModBadge.CUSTOM.toString().startsWith("custom "));
		assertEquals("", ModBadge.NONE.toString());
	}

	@Test
	public void theTooltipHasBothFullNames() {
		assertEquals("Episode: several maps in one package - Arcane Dimensions",
			mod("AD", "Arcane Dimensions", "episode").tooltip());
		assertEquals("Arcane Dimensions", mod("AD", "Arcane Dimensions", null).tooltip());
		assertEquals("Episode: several maps in one package", typeOnly("episode").tooltip());
		assertNull(ModBadge.NONE.tooltip());
	}

	@Test
	public void theNamesToFitIncludeModsCustomAndTypes() {
		assertTrue(ModBadge.modShortNames().containsAll(List.of("AD", "Nehahra", "custom")));
		assertTrue(ModBadge.typeShortNames().containsAll(List.of("ep", "jam", "sm")));
	}
}
