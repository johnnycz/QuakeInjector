package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.TestDatabase.Entry;
import de.haukerehfeld.quakeinjector.gui.PackageTable;
import de.haukerehfeld.quakeinjector.gui.PackageTableModel;
import de.haukerehfeld.quakeinjector.guimodel.Column;
import de.haukerehfeld.quakeinjector.guimodel.ModBadge;
import de.haukerehfeld.quakeinjector.guimodel.PackageInteractionViewModel;
import de.haukerehfeld.quakeinjector.guimodel.PackageListViewModel;
import de.haukerehfeld.quakeinjector.model.PackageList;
import de.haukerehfeld.quakeinjector.model.Requirement;
import de.haukerehfeld.quakeinjector.model.RequirementList;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Mod column in the real table: its values, sorting, the filter, and the badge drawn by its renderer.
 * Runs on the Swing event thread; needs no window, so it works headless.
 */
public class ModColumnTest {
	private static final int NAME = Column.getColumnNumber(Column.NAME);
	private static final int MOD = Column.getColumnNumber(Column.MOD);

	private PackageTable table;
	private PackageTableModel model;

	/** 5 AD maps and an AD episode, 5 Copper maps, one map with its own game directory, a plain Quake episode, one plain Quake map. */
	private void createTable() {
		List<Entry> entries = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			entries.add(new Entry("ad" + i).tags("mod=arcanedimensions"));
			entries.add(new Entry("cu" + i).tags("mod=copper"));
		}
		entries.add(new Entry("adep").tags("mod=ad", "type=episode"));
		entries.add(new Entry("own").commandline("-game own").tags("type=mod"));
		entries.add(new Entry("ep").tags("type=episode", "type=map"));
		entries.add(new Entry("plain"));
		List<Requirement> list = TestDatabase.parse(Entry.database(entries.toArray(new Entry[0])));
		PackageInteractionViewModel interaction = new PackageInteractionViewModel(null, null);
		PackageListViewModel listVm = new PackageListViewModel(interaction);
		listVm.setMapList(new PackageList(new RequirementList(new ArrayList<>(list))));
		model = new PackageTableModel(listVm, interaction);
		table = new PackageTable(model);
	}

	private int row(String id) {
		for (int row = 0; row < model.getRowCount(); row++) {
			if (id.equals(model.getValueAt(row, NAME))) {
				return row;
			}
		}
		throw new AssertionError("no row for " + id);
	}

	private ModBadge badge(String id) {
		return (ModBadge) model.getValueAt(row(id), MOD);
	}

	/** The ids in the order the table shows them. */
	private List<String> shownIds() {
		List<String> ids = new ArrayList<>();
		for (int viewRow = 0; viewRow < table.getRowCount(); viewRow++) {
			ids.add((String) model.getValueAt(table.convertRowIndexToModel(viewRow), NAME));
		}
		return ids;
	}

	@Test
	public void theColumnIsLeftOfTheTitle() {
		assertEquals(Column.getColumnNumber(Column.TITLE) - 1, MOD);
		assertEquals("Mod", Column.MOD.header);
	}

	@Test
	public void valuesForAModCustomATypeAndPlainQuake() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();

			assertEquals(new ModBadge(ModBadge.Kind.MOD, "ad", "AD", "Arcane Dimensions"), badge("ad1"));
			assertEquals(new ModBadge(ModBadge.Kind.MOD, "ad", "AD", "Arcane Dimensions", "episode"), badge("adep"));
			assertEquals("Copper", badge("cu3").shortName());
			assertSame(ModBadge.CUSTOM, badge("own"));
			assertEquals(ModBadge.Kind.NONE, badge("ep").kind());
			assertEquals("episode", badge("ep").type());
			assertSame(ModBadge.NONE, badge("plain"));
		});
	}

	@Test
	public void sortsByModThenTypeWithNothingLast() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();

			table.getRowSorter().setSortKeys(List.of(new RowSorter.SortKey(MOD, SortOrder.ASCENDING)));
			List<String> ids = shownIds();

			assertTrue(ids.subList(0, 5).stream().allMatch(id -> id.matches("ad[0-9]")), ids.toString());
			assertEquals("adep", ids.get(5), "AD with a type after AD without");
			assertTrue(ids.subList(6, 11).stream().allMatch(id -> id.startsWith("cu")), ids.toString());
			assertEquals(List.of("own", "ep", "plain"), ids.subList(11, 14), "custom, a type only, nothing");
		});
	}

	@Test
	public void theFilterMatchesBothParts() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();

			table.getRowSorter().setRowFilter(model.filter("arcane"));
			assertEquals(6, table.getRowCount());

			table.getRowSorter().setRowFilter(model.filter("copper"));
			assertEquals(5, table.getRowCount());

			table.getRowSorter().setRowFilter(model.filter("custom"));
			assertEquals(List.of("own"), shownIds());

			table.getRowSorter().setRowFilter(model.filter("several maps"));
			assertEquals(List.of("adep", "ep"), shownIds().stream().sorted().toList(), "the episodes, with and without a mod");
		});
	}

	@Test
	public void aTypeAloneIsANeutralOutlinedBadgeOnTheRight() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();
			table.clearSelection();
			Component c = renderer("ep");

			assertTrue(((JComponent) c).getToolTipText().startsWith("Episode"));
			BufferedImage image = paint(c);
			int middle = image.getHeight() / 2;
			assertNotEquals(c.getBackground().getRGB(), image.getRGB(image.getWidth() - 3, middle), "the outline");
			assertEquals(c.getBackground().getRGB(), image.getRGB(image.getWidth() - 5, middle), "not filled");
		});
	}

	@Test
	public void aModIsDrawnAsABadgeInItsColorWithTheFullNameAsTooltip() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();
			Component c = renderer("ad1");

			assertEquals("Arcane Dimensions", ((JComponent) c).getToolTipText());
			BufferedImage image = paint(c);
			int middle = image.getHeight() / 2;
			assertEquals(new Color(0x7A5230).getRGB(), image.getRGB(image.getWidth() - 5, middle), "AD brown, on the right");
			assertEquals(c.getBackground().getRGB(), image.getRGB(3, middle), "nothing on the left");
		});
	}

	@Test
	public void theTypeIsLeftOfTheMod() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();
			table.clearSelection();
			Component c = renderer("adep");

			assertEquals("Episode: several maps in one package - Arcane Dimensions", ((JComponent) c).getToolTipText());
			BufferedImage image = paint(c);
			int middle = image.getHeight() / 2;
			assertEquals(new Color(0x7A5230).getRGB(), image.getRGB(image.getWidth() - 5, middle), "AD on the right");
			int brownStart = image.getWidth() - 5;
			while (brownStart > 0 && image.getRGB(brownStart - 1, middle) != c.getBackground().getRGB()) {
				brownStart--;
			}
			boolean outlineLeftOfIt = false;
			for (int x = 0; x < brownStart - 1; x++) {
				outlineLeftOfIt |= image.getRGB(x, middle) != c.getBackground().getRGB();
			}
			assertTrue(outlineLeftOfIt, "the type's badge left of AD");
		});
	}

	@Test
	public void customIsAFilledBadge() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();
			table.clearSelection();
			Component c = renderer("own");

			BufferedImage image = paint(c);
			int middle = image.getHeight() / 2;
			Color fill = new Color(image.getRGB(image.getWidth() - 4, middle));
			assertNotEquals(c.getBackground().getRGB(), fill.getRGB(), "filled");
			assertTrue(fill.getBlue() > fill.getRed() && fill.getGreen() > fill.getRed(), "teal at the right end: " + fill);
			assertEquals(c.getBackground().getRGB(), image.getRGB(2, middle), "nothing on the left");
			assertNotNull(((JComponent) c).getToolTipText());
		});
	}

	@Test
	public void theColumnFitsTheWidestTypeAndMod() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			createTable();
			model.size(table);
			int width = table.getColumnModel().getColumn(MOD).getMaxWidth();
			java.awt.FontMetrics fm = table.getFontMetrics(table.getFont());

			assertEquals(width, table.getColumnModel().getColumn(MOD).getPreferredWidth());
			int widestMod = ModBadge.modShortNames().stream().mapToInt(fm::stringWidth).max().orElseThrow();
			int widestType = ModBadge.typeShortNames().stream().mapToInt(fm::stringWidth).max().orElseThrow();
			int needed = widestType + 10 + 3 + widestMod + 10;
			assertTrue(needed <= width, "fits: " + needed + " into " + width);
			assertTrue(width <= needed + 15, "no wider than needed: " + width);
		});
	}

	private Component renderer(String id) {
		int viewRow = table.convertRowIndexToView(row(id));
		return table.prepareRenderer(table.getCellRenderer(viewRow, MOD), viewRow, MOD);
	}

	private static BufferedImage paint(Component c) {
		c.setSize(110, Math.max(16, c.getPreferredSize().height));
		BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		c.paint(g);
		g.dispose();
		return image;
	}
}
