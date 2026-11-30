package shortener.storage;

import shortener.model.ShortLink;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class MemoryLinkStore implements LinkStore {
    private final Set<UUID> users = new LinkedHashSet<>();
    private final Map<String, ShortLink> links = new LinkedHashMap<>();

    @Override
    public void saveUser(UUID id) {
        users.add(id);
    }

    @Override
    public boolean hasUser(UUID id) {
        return users.contains(id);
    }

    @Override
    public void saveLink(ShortLink link) {
        links.put(link.getCode(), link);
    }

    @Override
    public Optional<ShortLink> findLink(String code) {
        return Optional.ofNullable(links.get(code));
    }

    @Override
    public List<ShortLink> linksOf(UUID owner) {
        List<ShortLink> found = new ArrayList<>();
        for (ShortLink link : links.values()) {
            if (link.getOwnerId().equals(owner)) {
                found.add(link);
            }
        }

        return found;
    }

    @Override
    public void deleteLink(String code) {
        links.remove(code);
    }

    @Override
    public List<ShortLink> expired(Instant now) {
        List<ShortLink> found = new ArrayList<>();
        for (ShortLink link : links.values()) {
            if (link.isExpired(now)) {
                found.add(link);
            }
        }

        return found;
    }

    @Override
    public boolean hasCode(String code) {
        return links.containsKey(code);
    }
}
