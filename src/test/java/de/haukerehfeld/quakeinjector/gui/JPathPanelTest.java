package de.haukerehfeld.quakeinjector.gui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A path panel with a base path (the Quake Engine field, relative to the Quake Directory): a typed or
 * selected path must point to the right file, whether it is relative to the base path or absolute, also
 * on another drive. Headless, on the event thread.
 */
public class JPathPanelTest {
	private static final String MISSING = "Doesn't exist!";

	@TempDir
	Path tmp;

	private File quakeDir;
	private File engineInQuakeDir;
	private File engineElsewhere;
	private JPathPanel panel;

	/** Like the Quake Engine check: the file has to exist */
	private static final JPathPanel.Verifier EXISTS = new JPathPanel.Verifier() {
		public boolean verify(File f) {
			return f.exists();
		}
		public String errorMessage(File f) {
			return f.exists() ? null : MISSING;
		}
	};

	@BeforeEach
	public void setUp() throws Exception {
		quakeDir = Files.createDirectories(tmp.resolve("quake")).toFile().getAbsoluteFile();
		engineInQuakeDir = Files.createFile(quakeDir.toPath().resolve("quakespasm.exe")).toFile();
		Path engines = Files.createDirectories(tmp.resolve("engines"));
		engineElsewhere = Files.createFile(engines.resolve("vkQuake.exe")).toFile().getAbsoluteFile();
	}

	private static void onEdt(Runnable r) throws Exception {
		SwingUtilities.invokeAndWait(r);
	}

	private void createPanel(File storedPath) throws Exception {
		onEdt(() -> panel = new JPathPanel(EXISTS, storedPath, quakeDir, JFileChooser.FILES_ONLY));
	}

	private <T extends Component> T child(Class<T> type) {
		for (Component c : panel.getComponents()) {
			if (type.isInstance(c)) {
				return type.cast(c);
			}
		}
		throw new AssertionError("no " + type.getSimpleName() + " in the panel");
	}

	/** Type into the field, as the user does: the panel checks the path on every change */
	private void type(String text) throws Exception {
		onEdt(() -> child(JTextField.class).setText(text));
	}

	private String errorText() {
		String text = child(JLabel.class).getText();
		return text == null ? "" : text;
	}

	@Test
	public void typedAbsolutePathIsUsedAsItIs() throws Exception {
		// the stored engine is relative (the usual case), then the user types a full path
		createPanel(new File("quakespasm.exe"));

		type(engineElsewhere.getPath());

		onEdt(() -> {
			assertEquals(engineElsewhere, panel.getPath());
			assertTrue(panel.verifies());
			assertNotEquals(MISSING, errorText());
		});
	}

	@Test
	public void typedRelativePathIsResolvedAgainstTheBasePath() throws Exception {
		// the stored engine is absolute (another drive on Windows), then the user types a relative path
		createPanel(engineElsewhere);

		type("quakespasm.exe");

		onEdt(() -> {
			assertEquals(engineInQuakeDir, panel.getPath());
			assertTrue(panel.verifies());
		});
	}

	@Test
	public void selectedFileInTheBasePathIsShownRelative() throws Exception {
		createPanel(new File(""));

		onEdt(() -> panel.setPath(engineInQuakeDir));

		onEdt(() -> {
			assertEquals("quakespasm.exe", child(JTextField.class).getText());
			assertEquals(engineInQuakeDir, panel.getPath().getAbsoluteFile().toPath().normalize().toFile());
			assertTrue(panel.verifies());
		});
	}

	@Test
	public void selectedFileOutsideTheBasePathIsShownAbsolute() throws Exception {
		// e.g. /usr/games/quakespasm with the Quake Directory /home/user/.quakespasm: not ../../../usr/games/quakespasm
		createPanel(new File("quakespasm.exe"));

		onEdt(() -> panel.setPath(engineElsewhere));

		onEdt(() -> {
			assertEquals(engineElsewhere.getPath(), child(JTextField.class).getText());
			assertEquals(engineElsewhere, panel.getPath());
			assertTrue(panel.verifies());
		});
	}

	@Test
	public void selectedFileOnAnotherDriveIsKeptAbsolute() throws Exception {
		// Windows only: paths on different drives can't be made relative to each other
		String quakeDrive = quakeDir.toPath().getRoot().toString();
		File otherDrive = new File(quakeDrive.toUpperCase().startsWith("Z:") ? "Y:\\" : "Z:\\");
		assumeTrue(otherDrive.isAbsolute(), "not Windows: every absolute path shares the root /");
		File exe = new File(otherDrive, "jan\\quake-engines\\vkquake\\vkQuake.exe");
		createPanel(new File("quakespasm.exe"));

		onEdt(() -> panel.setPath(exe));

		onEdt(() -> {
			assertEquals(exe.getPath(), child(JTextField.class).getText());
			assertEquals(exe, panel.getPath());
		});
	}

	@Test
	public void selectedFileSharingOnlyTheRootIsKeptAbsolute() throws Exception {
		// Unix only, the counterpart of another drive on Windows: the paths only share the root /
		assumeTrue(File.separatorChar == '/', "Windows: see selectedFileOnAnotherDriveIsKeptAbsolute");
		File quakeDir = new File("/home/user/.quakespasm");
		File exe = new File("/usr/games/quakespasm");
		onEdt(() -> panel = new JPathPanel(EXISTS, new File("quakespasm"), quakeDir, JFileChooser.FILES_ONLY));

		onEdt(() -> panel.setPath(exe));

		onEdt(() -> {
			assertEquals("/usr/games/quakespasm", child(JTextField.class).getText());
			assertEquals(exe, panel.getPath());
		});
	}
}
