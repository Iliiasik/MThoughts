package mt.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtomicFilesTest {

    @TempDir
    Path dir;

    @Test
    void aFileIsWrittenAndReplacedWithoutLeavingATemporaryCopy() throws IOException {
        Path file = dir.resolve("config.json");

        AtomicFiles.writeString(file, "first");
        AtomicFiles.writeString(file, "второй");

        assertEquals("второй", Files.readString(file, StandardCharsets.UTF_8));
        assertFalse(Files.exists(dir.resolve("config.json.tmp")), "the temporary copy was left behind");
    }

    @Test
    void missingFoldersAreCreated() throws IOException {
        Path file = dir.resolve("a").resolve("b").resolve("slides.json");

        AtomicFiles.writeString(file, "{}");

        assertEquals("{}", Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void aFailedReplaceReportsTheErrorAndCleansUp() throws IOException {
        Path blocked = dir.resolve("blocked");
        Files.createDirectories(blocked.resolve("inside"));

        assertThrows(IOException.class, () -> AtomicFiles.writeString(blocked, "data"));

        assertTrue(Files.isDirectory(blocked.resolve("inside")), "what was in the way was damaged");
        assertFalse(Files.exists(dir.resolve("blocked.tmp")), "the temporary copy was left behind");
    }
}
