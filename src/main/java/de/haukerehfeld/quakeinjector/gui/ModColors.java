package de.haukerehfeld.quakeinjector.gui;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Paint;
import java.util.Map;

/**
 * The colors of the Mod column's badges: picked for the well-known mods to fit their look (AD brown,
 * Copper yellowish orange, Alkaline light metallic blue, ...); any other mod gets one of the spare
 * colors, by its id, so always the same; "custom" an indigo to teal gradient with white text. The text
 * is dark on light badges and white on dark ones.
 */
final class ModColors {
	private static final Map<String, Color> KNOWN = Map.ofEntries(
		Map.entry("ad", new Color(0x7A5230)),
		Map.entry("copper", new Color(0xE3A33A)),
		Map.entry("alkaline", new Color(0xA7C1D3)),
		Map.entry("quoth", new Color(0x3E7D3A)),
		Map.entry("rubicon", new Color(0xA83232)),
		Map.entry("hipnotic", new Color(0x6B5B95)),
		Map.entry("rogue", new Color(0x2F5F9E)),
		Map.entry("drake", new Color(0x5E6B2F)),
		Map.entry("nehahra", new Color(0x6A3358)),
		Map.entry("zer", new Color(0x4A4A4A)),
		Map.entry("mg1", new Color(0x2E7F7F)),
		Map.entry("mg3", new Color(0x4F6D7A)));

	/** Alkaline's metallic sheen, top to bottom. */
	private static final Color ALKALINE_TOP = new Color(0xC3D6E3);
	private static final Color ALKALINE_BOTTOM = new Color(0x8EABBF);

	private static final Color[] SPARE = {
		new Color(0x8E24AA), new Color(0xC2185B), new Color(0x00838F), new Color(0x7CB342),
		new Color(0x5C6BC0), new Color(0xF06292), new Color(0xBF360C), new Color(0x546E7A),
	};

	static final Color DARK_TEXT = new Color(0x202020);
	static final Color LIGHT_TEXT = Color.WHITE;

	private ModColors() {
	}

	/** The badge's color. */
	static Color background(String modId) {
		Color known = KNOWN.get(modId);
		if (known != null) {
			return known;
		}
		return SPARE[Math.floorMod(modId == null ? 0 : modId.hashCode(), SPARE.length)];
	}

	/** "custom": a gradient, left to right, unlike the solid colors of the known mods. */
	private static final Color CUSTOM_LEFT = new Color(0x5B4FB0);
	private static final Color CUSTOM_RIGHT = new Color(0x23807A);

	/** The fill of a "custom" badge over its width. */
	static Paint customFill(int left, int right) {
		return new GradientPaint(left, 0, CUSTOM_LEFT, right, 0, CUSTOM_RIGHT);
	}

	/** What to fill the badge with: its color, or for Alkaline a metallic gradient over the badge's height. */
	static Paint fill(String modId, int top, int bottom) {
		if ("alkaline".equals(modId)) {
			return new GradientPaint(0, top, ALKALINE_TOP, 0, bottom, ALKALINE_BOTTOM);
		}
		return background(modId);
	}

	/** Dark text on a light badge, white on a dark one. */
	static Color text(String modId) {
		Color c = background(modId);
		double luminance = (0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue()));
		// about where white and the dark text have the same contrast
		return luminance > 0.2 ? DARK_TEXT : LIGHT_TEXT;
	}

	/** sRGB channel to linear light, as for the WCAG relative luminance. */
	private static double channel(int value) {
		double v = value / 255.0;
		return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
	}
}
