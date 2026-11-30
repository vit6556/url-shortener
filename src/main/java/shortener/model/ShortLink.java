package shortener.model;

import java.time.Instant;
import java.util.UUID;

public final class ShortLink {
    private final String code;
    private final UUID ownerId;
    private final String originalUrl;
    private final Instant expiresAt;
    private int clickLimit;
    private int clicks;

    public ShortLink(String code, UUID ownerId, String originalUrl, int clickLimit, Instant expiresAt) {
        this.code = code;
        this.ownerId = ownerId;
        this.originalUrl = originalUrl;
        this.clickLimit = clickLimit;
        this.expiresAt = expiresAt;
    }

    public String getCode() {
        return code;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getClickLimit() {
        return clickLimit;
    }

    public int getClicks() {
        return clicks;
    }

    public void registerClick() {
        clicks++;
    }

    public boolean isExhausted() {
        return clicks >= clickLimit;
    }

    // В момент истечения ссылка уже недоступна.
    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void changeLimit(int clickLimit) {
        this.clickLimit = clickLimit;
    }
}
