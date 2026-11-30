package shortener.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import shortener.config.AppConfig;
import shortener.storage.MemoryLinkStore;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinkServiceTest {
    private static final String URL = "https://www.baeldung.com/java-9-http-client";

    private MemoryLinkStore store;
    private LinkService service;

    @BeforeEach
    void setUp() {
        store = new MemoryLinkStore();
        service = new LinkService(store, new AppConfig(3600, 10, 6, "clck.ru", 5));
    }

    @Test
    void sameUrlDifferentUsers() {
        ServiceResult first = service.shorten(null, URL, 10);
        ServiceResult second = service.shorten(null, URL, 10);

        assertTrue(first.isSuccess());
        assertTrue(second.isSuccess());
        assertNotEquals(first.getUserId(), second.getUserId());
        assertNotEquals(codeOf(first), codeOf(second));
    }

    @Test
    void oneUserKeepsSeveralLinks() {
        ServiceResult first = service.shorten(null, URL, 10);
        ServiceResult second = service.shorten(first.getUserId(), URL, 4);

        assertEquals(first.getUserId(), second.getUserId());
        assertEquals(2, store.linksOf(first.getUserId()).size());
        String list = service.links(first.getUserId()).getMessage();
        assertTrue(list.contains(codeOf(first)));
        assertTrue(list.contains(codeOf(second)));
        assertTrue(list.contains(URL));
    }

    @Test
    void lastClick() {
        ServiceResult created = service.shorten(null, URL, 2);
        String code = codeOf(created);

        ServiceResult first = service.open(code);
        ServiceResult second = service.open(code);
        ServiceResult third = service.open(code);

        assertTrue(first.isSuccess());
        assertFalse(first.getMessage().contains("исчерпан"));
        assertTrue(second.isSuccess());
        assertTrue(second.getMessage().contains("исчерпан"));
        assertTrue(second.getMessage().contains(URL));
        assertFalse(third.isSuccess());
        assertTrue(third.getMessage().contains("недоступна"));
        assertEquals(2, store.findLink(code).orElseThrow().getClicks());
    }

    @Test
    void strangerCannotDelete() {
        ServiceResult owner = service.shorten(null, URL, 3);
        UUID other = service.shorten(null, "https://example.org", 3).getUserId();

        ServiceResult denied = service.delete(other, codeOf(owner));

        assertFalse(denied.isSuccess());
        assertTrue(denied.getMessage().contains("владелец"));
        assertTrue(store.findLink(codeOf(owner)).isPresent());
    }

    @Test
    void strangerCannotChangeLimit() {
        ServiceResult owner = service.shorten(null, URL, 3);
        UUID other = service.shorten(null, "https://example.org", 3).getUserId();

        ServiceResult denied = service.updateLimit(other, codeOf(owner), 9);

        assertFalse(denied.isSuccess());
        assertTrue(denied.getMessage().contains("владелец"));
        assertEquals(3, store.findLink(codeOf(owner)).orElseThrow().getClickLimit());
    }

    @Test
    void ownerChangesLimit() {
        ServiceResult owner = service.shorten(null, URL, 3);

        ServiceResult updated = service.updateLimit(owner.getUserId(), codeOf(owner), 8);

        assertTrue(updated.isSuccess());
        assertEquals(8, store.findLink(codeOf(owner)).orElseThrow().getClickLimit());
    }

    @Test
    void expiredLinkIsNotOpened() throws Exception {
        service = new LinkService(store, new AppConfig(1, 10, 6, "clck.ru", 5));
        ServiceResult created = service.shorten(null, URL, 5);
        String code = codeOf(created);
        Thread.sleep(1100);

        ServiceResult opened = service.open(code);

        assertFalse(opened.isSuccess());
        assertTrue(opened.getMessage().contains("истёк"));
        assertTrue(store.findLink(code).isEmpty());
    }

    @Test
    void purgeNotifies() throws Exception {
        service = new LinkService(store, new AppConfig(1, 10, 6, "clck.ru", 5));
        ServiceResult created = service.shorten(null, URL, 5);
        Thread.sleep(1100);

        assertTrue(service.purgeExpired().get(0).contains("истёк"));
        assertTrue(store.findLink(codeOf(created)).isEmpty());
    }

    @Test
    void rejectsJavascriptUrl() {
        ServiceResult result = service.shorten(null, "javascript:alert(1)", 10);

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("http"));
    }

    @Test
    void rejectsZeroLimit() {
        ServiceResult result = service.shorten(null, URL, 0);

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("больше нуля"));
    }

    private static String codeOf(ServiceResult result) {
        String prefix = "Короткая ссылка: ";
        int start = result.getMessage().indexOf(prefix);
        assertTrue(start >= 0, result.getMessage());
        String line = result.getMessage().substring(start + prefix.length()).lines().findFirst().orElseThrow();

        return line.substring(line.lastIndexOf('/') + 1);
    }
}
