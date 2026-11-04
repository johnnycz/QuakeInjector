package de.haukerehfeld.quakeinjector.gui;

import de.haukerehfeld.quakeinjector.guimodel.ModBadge;

import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.table.TableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;

/**
 * Draws the Mod column, right-aligned, so the mod badges line up next to the titles: the mod at the
 * right edge (a recognized mod as a rounded badge in its color, {@link ModColors}; "custom" as a badge
 * with a gradient), the package type left of it as a grey outlined badge with its short name ("ep",
 * "jam", "sm"). Nothing for plain Quake without a type. The tooltip has both full names. The text is
 * painted directly, never interpreted as HTML. The row background and selection come from the table
 * ({@code PackageTable.prepareRenderer} sets them on this component).
 */
final class ModBadgeRenderer extends JComponent implements TableCellRenderer {
	/** Inside a badge, left and right of the text. */
	private static final int PADDING = 5;
	/** Between the badges and the cell's edges. */
	private static final int MARGIN = 2;
	/** Between the type and the mod badge. */
	private static final int GAP = 3;
	private static final int ARC = 8;
	/** Extra room in the column, for a look and feel that renders text a little wider still. */
	private static final int SLACK = 2;
	/** Antialiased, fractional widths: at least as wide as the painted text. */
	private static final FontRenderContext MEASURE = new FontRenderContext(null, true, true);

	private ModBadge badge = ModBadge.NONE;
	private boolean selected;

	ModBadgeRenderer() {
		setOpaque(true);
	}

	@Override
	public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
	                                               boolean hasFocus, int row, int column) {
		badge = value instanceof ModBadge b ? b : ModBadge.NONE;
		selected = isSelected;
		setFont(table.getFont());
		setToolTipText(badge.tooltip());
		return this;
	}

	@Override
	public Dimension getPreferredSize() {
		int width = 2 * MARGIN;
		if (badge.kind() != ModBadge.Kind.NONE) {
			width += badgeWidth(getFont(), badge.shortName());
		}
		if (badge.type() != null) {
			width += badgeWidth(getFont(), badge.typeShortName()) + GAP;
		}
		return new Dimension(width, getFontMetrics(getFont()).getHeight());
	}

	/**
	 * The width the column needs for the widest type next to the widest badge of a well-known mod or
	 * custom; a longer name (a rare mod) is cut off, its tooltip has it all.
	 */
	static int columnWidth(Font font) {
		return widest(font, ModBadge.typeShortNames()) + GAP + widest(font, ModBadge.modShortNames())
			+ 2 * MARGIN + SLACK;
	}

	private static int widest(Font font, Iterable<String> names) {
		int widest = 0;
		for (String name : names) {
			widest = Math.max(widest, badgeWidth(font, name));
		}
		return widest;
	}

	/**
	 * Measured as painted, with antialiased text: its glyphs can be wider than the component's plain
	 * {@code FontMetrics} say, which would cut off the widest name.
	 */
	private static int badgeWidth(Font font, String text) {
		return (int) Math.ceil(font.getStringBounds(text, MEASURE).getWidth()) + 2 * PADDING;
	}

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setColor(getBackground());
			g2.fillRect(0, 0, getWidth(), getHeight());
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g2.setFont(getFont());

			int right = getWidth() - MARGIN;
			if (badge.kind() != ModBadge.Kind.NONE) {
				int width = Math.min(badgeWidth(getFont(), badge.shortName()), right - MARGIN);
				int left = right - width;
				if (badge.kind() == ModBadge.Kind.CUSTOM) {
					filled(g2, badge.shortName(), left, width, ModColors.customFill(left, right), ModColors.LIGHT_TEXT);
				} else {
					filled(g2, badge.shortName(), left, width, ModColors.fill(badge.id(), 1, getHeight() - 1),
						ModColors.text(badge.id()));
				}
				right = left - GAP;
			}
			if (badge.type() != null) {
				int width = badgeWidth(getFont(), badge.typeShortName());
				if (right - width >= 0) {
					outlined(g2, badge.typeShortName(), right - width, width);
				}
			}
		} finally {
			g2.dispose();
		}
	}

	private void filled(Graphics2D g2, String text, int left, int width, Paint fill, Color textColor) {
		Graphics2D g = (Graphics2D) g2.create();
		try {
			g.setPaint(fill);
			g.fillRoundRect(left, 1, width, getHeight() - 2, ARC, ARC);
			g.setColor(textColor);
			g.clipRect(left, 1, width, getHeight() - 2);
			g.drawString(text, left + PADDING, textY(g));
		} finally {
			g.dispose();
		}
	}

	/** Neutral: an outline in the theme's grey, so color always means a mod. */
	private void outlined(Graphics2D g2, String text, int left, int width) {
		Graphics2D g = (Graphics2D) g2.create();
		try {
			g.setColor(selected ? getForeground() : neutralColor());
			g.drawRoundRect(left, 1, width - 1, getHeight() - 3, ARC, ARC);
			g.clipRect(left, 1, width, getHeight() - 2);
			g.drawString(text, left + PADDING, textY(g));
		} finally {
			g.dispose();
		}
	}

	private int textY(Graphics2D g) {
		FontMetrics fm = g.getFontMetrics();
		return (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
	}

	private static Color neutralColor() {
		Color c = UIManager.getColor("Label.disabledForeground");
		return c != null ? c : Color.GRAY;
	}
}
