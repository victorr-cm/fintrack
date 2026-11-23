package fintrack.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Writes an exported report (UC-07). Lives in storage because only importer and storage touch files. */
public final class ReportFile {

    private ReportFile() {
    }

    public static boolean exists(Path file) {
        return Files.exists(file);
    }

    /**
     * Writes via a temporary file and an atomic move, like the data files, so a failed export never leaves
     * a half-written report behind.
     *
     * @throws IllegalArgumentException if the folder is missing, the target is a folder, or the file exists
     *                                  and {@code overwrite} is false
     */
    public static void write(Path file, String text, boolean overwrite) throws IOException {
        Path folder = file.toAbsolutePath().getParent();
        if (folder == null || !Files.isDirectory(folder)) {
            throw new IllegalArgumentException("Folder does not exist: " + folder);
        }
        if (Files.isDirectory(file)) {
            throw new IllegalArgumentException(file + " is a folder; give a file name, e.g. " + file.resolve("report.csv"));
        }
        if (!overwrite && Files.exists(file)) {
            throw new IllegalArgumentException("File " + file + " already exists");
        }
        // A unique temp name, so a user's own "report.csv.tmp" is never touched
        Path tmp = Files.createTempFile(folder, "fintrack-export-", ".tmp");
        try {
            Files.writeString(tmp, text, StandardCharsets.UTF_8);
            if (overwrite) {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } else {
                // No REPLACE_EXISTING: a file created after the check above is still not overwritten (FR-10)
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
            }
        } catch (FileAlreadyExistsException e) {
            throw new IllegalArgumentException("File " + file + " already exists", e);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
