package shortener.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class AppConfig {
    private final int ttlSeconds;
    private final int defaultClickLimit;
    private final int codeLength;
    private final String publicHost;
    private final int cleanupPeriodSeconds;

    public AppConfig(
            int ttlSeconds,
            int defaultClickLimit,
            int codeLength,
            String publicHost,
            int cleanupPeriodSeconds
    ) {
        this.ttlSeconds = ttlSeconds;
        this.defaultClickLimit = defaultClickLimit;
        this.codeLength = codeLength;
        this.publicHost = publicHost;
        this.cleanupPeriodSeconds = cleanupPeriodSeconds;
    }

    public static AppConfig load(Path path) {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path)) {
            properties.load(reader);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Не удалось прочитать " + path);
        }

        return new AppConfig(
                number(properties, "ttl.seconds"),
                number(properties, "default.click.limit"),
                number(properties, "code.length"),
                text(properties, "public.host"),
                number(properties, "cleanup.period.seconds")
        );
    }

    public int getTtlSeconds() {
        return ttlSeconds;
    }

    public int getDefaultClickLimit() {
        return defaultClickLimit;
    }

    public int getCodeLength() {
        return codeLength;
    }

    public String getPublicHost() {
        return publicHost;
    }

    public int getCleanupPeriodSeconds() {
        return cleanupPeriodSeconds;
    }

    private static String text(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("В конфигурации нет параметра " + key + ".");
        }

        return value.strip();
    }

    private static int number(Properties properties, String key) {
        try {
            int value = Integer.parseInt(properties.getProperty(key, "").strip());
            if (value < 1) {
                throw new NumberFormatException();
            }

            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Параметр " + key + " должен быть целым числом больше нуля.");
        }
    }
}
