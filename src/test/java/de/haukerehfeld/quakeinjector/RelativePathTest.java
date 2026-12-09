package de.haukerehfeld.quakeinjector;

import de.haukerehfeld.quakeinjector.utils.RelativePath;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class RelativePathTest {

    @Test
    public void producesRelativePaths() {
        assertRelative("d/e", "/a/b/c", "/a/b/c/d/e");
        assertRelative("../c2/d/e", "/a/b/c", "/a/b/c2/d/e");
        assertRelative("e", "/a/b/c/d", "/a/b/c/d/e");
        assertRelative("../../../x/y/z", "/a/b/c", "/x/y/z");
        assertRelative("..", "/foo/bar", "/foo");
    }

    @Test
    public void relativeHomeIsTakenFromTheWorkingDirectory() {
        File file = new File("quake", "id1/pak0.pak").getAbsoluteFile();

        assertEquals(new File("id1", "pak0.pak"), RelativePath.getRelativePath(new File("quake"), file));
    }

    @Test
    public void unnormalizedHomeGivesThePathFromItsNormalForm() {
        File home = new File(new File("/a/b").getAbsoluteFile(), ".");
        File file = new File("/a/b/c/d").getAbsoluteFile();

        assertEquals(new File("c", "d"), RelativePath.getRelativePath(home, file));
    }

    @Test
    public void fileOnAnotherDriveStaysAbsolute() {
        // Windows only: paths on different drives can't be made relative to each other
        File quakeDir = new File("C:\\quake");
        File other = otherDrive(quakeDir);
        assumeTrue(other.isAbsolute(), "not Windows: every absolute path shares the root /");
        File file = new File(other, "jan\\vkQuake.exe");

        assertEquals(file, RelativePath.getRelativePath(quakeDir, file));
        assertEquals(file, RelativePath.relativeIfInside(quakeDir, file));
    }

    @Test
    public void fileSharingOnlyTheRootStaysAbsolute() {
        // Unix only, the counterpart of another drive on Windows: the paths only share the root /
        assumeTrue(File.separatorChar == '/', "Windows: see fileOnAnotherDriveStaysAbsolute");
        File quakeDir = new File("/home/user/.quakespasm");
        File file = new File("/usr/games/quakespasm");

        assertEquals(new File("../../../usr/games/quakespasm"), RelativePath.getRelativePath(quakeDir, file));
        assertEquals(file, RelativePath.relativeIfInside(quakeDir, file));
    }

    @Test
    public void relativeIfInsideGivesTheRelativePathForAFileInside() {
        File home = new File("/a/quake").getAbsoluteFile();

        assertEquals(new File("bin", "quakespasm"),
            RelativePath.relativeIfInside(home, new File(home, "bin/quakespasm")));
        assertEquals(new File(""), RelativePath.relativeIfInside(home, home));
    }

    @Test
    public void relativeIfInsideKeepsAFileOutsideAbsolute() {
        File home = new File("/home/user/.quakespasm").getAbsoluteFile();
        File engine = new File("/usr/games/quakespasm").getAbsoluteFile();
        File sibling = new File("/home/user/.quakespasm2/quakespasm").getAbsoluteFile();

        assertEquals(engine, RelativePath.relativeIfInside(home, engine));
        assertEquals(sibling, RelativePath.relativeIfInside(home, sibling), "a name starting the same isn't inside");
        assertEquals(new File("/home/user").getAbsoluteFile(), RelativePath.relativeIfInside(home, home.getParentFile()));
    }

    private static File otherDrive(File path) {
        Path root = path.toPath().getRoot();
        return new File(root != null && root.toString().toUpperCase().startsWith("Z:") ? "Y:\\" : "Z:\\");
    }

    private void assertRelative(String expectedPath, String home, String file) {
        var relative = RelativePath.getRelativePath(new File(home), new File(file));
        expectedPath = expectedPath.replace('/', File.separatorChar);
        assertEquals(expectedPath, relative.getPath());
    }
}
