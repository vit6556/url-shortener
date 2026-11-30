package shortener.cli;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import shortener.config.AppConfig;
import shortener.service.LinkService;
import shortener.storage.MemoryLinkStore;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandLoopTest {
    private CommandLoop loop;

    @BeforeEach
    void setUp() {
        AppConfig config = new AppConfig(60, 10, 6, "clck.ru", 5);
        loop = new CommandLoop(new LinkService(new MemoryLinkStore(), config), config);
    }

    @Test
    void firstShortenShowsUuid() {
        String created = loop.execute("shorten https://www.baeldung.com/java-9-http-client").text();

        UUID userId = userOf(created);
        assertTrue(created.contains("Короткая ссылка: clck.ru/"));
        assertTrue(created.contains("Лимит переходов: 10"));
        assertEquals("Ваш идентификатор: " + userId, loop.execute("whoami").text());
    }

    @Test
    void newUser() {
        String first = loop.execute("shorten https://www.baeldung.com/java-9-http-client").text();
        loop.execute("new");
        String second = loop.execute("shorten https://www.baeldung.com/java-9-http-client").text();

        assertNotEquals(userOf(first), userOf(second));
        assertNotEquals(codeOf(first), codeOf(second));
        assertTrue(second.contains("https://www.baeldung.com/java-9-http-client"));
    }

    @Test
    void purgeReportsExpiry() throws Exception {
        AppConfig config = new AppConfig(1, 10, 6, "clck.ru", 5);
        LinkService localService = new LinkService(new MemoryLinkStore(), config);
        CommandLoop localLoop = new CommandLoop(localService, config);
        String created = localLoop.execute("shorten https://www.baeldung.com/java-9-http-client 3").text();
        UUID owner = userOf(created);
        String code = codeOf(created);
        localLoop.execute("new");
        Thread.sleep(1100);

        String removed = localService.purgeExpired().get(0);
        String switched = localLoop.execute("switch " + owner).text();

        assertTrue(removed.contains("Срок жизни clck.ru/" + code + " истёк. Ссылка удалена."));
        assertTrue(switched.contains("Текущий пользователь: " + owner));
    }

    @Test
    void helpListsExamples() {
        String help = loop.execute("help").text();

        assertTrue(help.contains("shorten <адрес> [лимит]"));
        assertTrue(help.contains("open <код>"));
        assertTrue(help.contains("limit <код> <лимит>"));
        assertTrue(help.contains("switch <uuid>"));
    }

    @Test
    void openByCode() {
        String created = loop.execute("shorten https://example.com/a 5").text();
        String code = codeOf(created);

        String bare = loop.execute("open " + code).text();
        String prefixed = loop.execute("open clck.ru/" + code).text();

        assertTrue(bare.contains("https://example.com/a"));
        assertTrue(prefixed.contains("https://example.com/a"));
    }

    @Test
    void openStopsWhenClickLimitIsSpent() {
        String created = loop.execute("shorten https://example.com/item 1").text();
        String code = codeOf(created);

        String last = loop.execute("open " + code).text();
        String blocked = loop.execute("open " + code).text();

        assertTrue(last.contains("исчерпан"));
        assertTrue(blocked.contains("недоступна"));
    }

    @Test
    void strangerLimitSaysOwnerOnly() {
        String created = loop.execute("shorten https://example.com 5").text();
        loop.execute("new");
        loop.execute("shorten https://example.org");

        String denied = loop.execute("limit " + codeOf(created) + " 3").text();

        assertTrue(denied.contains("владелец"));
        assertFalse(denied.contains("изменён"));
    }

    private static UUID userOf(String message) {
        String prefix = "Ваш идентификатор: ";
        int start = message.indexOf(prefix);
        assertTrue(start >= 0, message);
        String line = message.substring(start + prefix.length()).lines().findFirst().orElseThrow().strip();

        return UUID.fromString(line);
    }

    private static String codeOf(String message) {
        String prefix = "Короткая ссылка: ";
        int start = message.indexOf(prefix);
        assertTrue(start >= 0, message);
        String line = message.substring(start + prefix.length()).lines().findFirst().orElseThrow();

        return line.substring(line.lastIndexOf('/') + 1);
    }
}
