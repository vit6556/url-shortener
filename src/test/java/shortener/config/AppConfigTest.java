package shortener.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppConfigTest {
    @TempDir
    Path directory;

    @Test
    void readsTtlAndDefaultLimit() throws Exception {
        Path file = write("""
                ttl.seconds=7200
                default.click.limit=4
                code.length=8
                public.host=short.test
                cleanup.period.seconds=15
                """);

        AppConfig config = AppConfig.load(file);

        assertEquals(7200, config.getTtlSeconds());
        assertEquals(4, config.getDefaultClickLimit());
        assertEquals(8, config.getCodeLength());
        assertEquals("short.test", config.getPublicHost());
        assertEquals(15, config.getCleanupPeriodSeconds());
    }

    @Test
    void missingFileNamesThePath() {
        Path file = directory.resolve("application.properties");

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> AppConfig.load(file));

        assertTrue(exception.getMessage().contains("application.properties"));
    }

    private Path write(String content) throws IOException {
        Path file = directory.resolve("application.properties");
        Files.writeString(file, content);

        return file;
    }
}
