package shortener.storage;

import shortener.model.ShortLink;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LinkStore {
    void saveUser(UUID id);

    boolean hasUser(UUID id);

    void saveLink(ShortLink link);

    Optional<ShortLink> findLink(String code);

    List<ShortLink> linksOf(UUID owner);

    void deleteLink(String code);

    List<ShortLink> expired(Instant now);

    boolean hasCode(String code);
}
