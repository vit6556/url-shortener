package shortener.service;

import java.util.UUID;

public final class ServiceResult {
    private final boolean success;
    private final String message;
    private final UUID userId;

    private ServiceResult(boolean success, String message, UUID userId) {
        this.success = success;
        this.message = message;
        this.userId = userId;
    }

    public static ServiceResult ok(String message) {
        return new ServiceResult(true, message, null);
    }

    public static ServiceResult ok(String message, UUID userId) {
        return new ServiceResult(true, message, userId);
    }

    public static ServiceResult fail(String message) {
        return new ServiceResult(false, message, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public UUID getUserId() {
        return userId;
    }
}
