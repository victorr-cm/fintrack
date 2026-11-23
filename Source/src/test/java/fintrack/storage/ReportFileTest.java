package fintrack.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ReportFileTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("TC-REP-07 export writes the file; an existing file is replaced only when overwrite is allowed")
    void writeAndOverwrite() throws IOException {
        Path file = dir.resolve("report.csv");
        assertFalse(ReportFile.exists(file));

        ReportFile.write(file, "first\n", false);
        assertTrue(ReportFile.exists(file));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ReportFile.write(file, "second\n", false));
        assertTrue(e.getMessage().contains("already exists"), e.getMessage());
        assertEquals("first\n", Files.readString(file));

        ReportFile.write(file, "second\n", true);
        assertEquals("second\n", Files.readString(file));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of("report.csv"), files.map(p -> p.getFileName().toString()).toList());
        }
    }

    @Test
    @DisplayName("TC-REP-07 a folder as the target is refused; a user's own .tmp file is never touched")
    void folderTargetAndUserTmpFile() throws IOException {
        Path userTmp = dir.resolve("report.csv.tmp");
        Files.writeString(userTmp, "mine");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ReportFile.write(dir, "x", true));
        ReportFile.write(dir.resolve("report.csv"), "report", false);

        assertTrue(e.getMessage().contains("is a folder"), e.getMessage());
        assertEquals("mine", Files.readString(userTmp));
    }

    @Test
    @DisplayName("TC-REP-07 a missing folder gives a clear error instead of 'file not found'")
    void missingFolder() {
        Path file = dir.resolve("no-such-folder").resolve("report.csv");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ReportFile.write(file, "x", false));
        assertTrue(e.getMessage().startsWith("Folder does not exist"), e.getMessage());
    }
}
