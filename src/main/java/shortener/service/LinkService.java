package shortener.service;

import shortener.config.AppConfig;
import shortener.model.ShortLink;
import shortener.storage.LinkStore;

import java.awt.Desktop;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public final class LinkService {
    private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final LinkStore store;
    private final AppConfig config;
    private final Random random = new Random();

    public LinkService(LinkStore store, AppConfig config) {
        this.store = store;
        this.config = config;
    }

    public synchronized ServiceResult shorten(UUID userId, String url, int limit) {
        String urlError = validateUrl(url);
        if (urlError != null) {
            return ServiceResult.fail(urlError);
        }

        if (limit < 1) {
            return ServiceResult.fail("Лимит переходов - целое число больше нуля.");
        }

        UUID owner = userId;

        String idLine = "";
        if (owner == null) {
            owner = UUID.randomUUID();
            store.saveUser(owner);
            idLine = "Ваш идентификатор: " + owner + "\n";
        }

        String code = uniqueCode();

        Instant expiresAt = Instant.now().plusSeconds(config.getTtlSeconds());
        ShortLink link = new ShortLink(code, owner, url, limit, expiresAt);
        store.saveLink(link);

        return ServiceResult.ok(idLine + linkText(link, false), owner);
    }

    public synchronized ServiceResult open(String rawCode) {
        String code = extractCode(rawCode);
        if (code == null) {
            return ServiceResult.fail("Укажите код ссылки. Пример: open 7o7Ay6");
        }

        ShortLink link = store.findLink(code).orElse(null);
        if (link == null) {
            return ServiceResult.fail("Ссылка не найдена.");
        }

        if (link.isExpired(Instant.now())) {
            return removeExpired(link);
        }

        if (link.isExhausted()) {
            return ServiceResult.fail("Ссылка " + display(link) + " недоступна: лимит переходов исчерпан.");
        }

        link.registerClick();

        StringBuilder text = new StringBuilder();
        try {
            Desktop.getDesktop().browse(URI.create(link.getOriginalUrl()));
            text.append("Открыт адрес: ").append(link.getOriginalUrl());
        } catch (Exception exception) {
            text.append("Браузер недоступен. Адрес: ").append(link.getOriginalUrl());
        }

        text.append('\n').append("Переходы: ").append(link.getClicks()).append(" из ").append(link.getClickLimit());

        if (link.isExhausted()) {
            text.append('\n').append(limitExhausted(link));
        }

        return ServiceResult.ok(text.toString());
    }

    public synchronized ServiceResult links(UUID userId) {
        List<ShortLink> links = store.linksOf(userId);
        if (links.isEmpty()) {
            return ServiceResult.ok("У вас пока нет ссылок.");
        }

        StringBuilder text = new StringBuilder();
        for (int index = 0; index < links.size(); index++) {
            if (index > 0) {
                text.append("\n\n");
            }

            text.append(linkText(links.get(index), true));
        }

        return ServiceResult.ok(text.toString());
    }

    public synchronized ServiceResult updateLimit(UUID userId, String rawCode, int newLimit) {
        if (newLimit < 1) {
            return ServiceResult.fail("Лимит переходов - целое число больше нуля.");
        }

        String code = extractCode(rawCode);
        if (code == null) {
            return ServiceResult.fail("Укажите код ссылки. Пример: limit 7o7Ay6 10");
        }

        ShortLink link = store.findLink(code).orElse(null);
        if (link == null) {
            return ServiceResult.fail("Ссылка не найдена.");
        }

        if (!link.getOwnerId().equals(userId)) {
            return ServiceResult.fail("Изменить лимит может только владелец ссылки.");
        }

        if (link.isExpired(Instant.now())) {
            return removeExpired(link);
        }

        link.changeLimit(newLimit);

        StringBuilder text = new StringBuilder("Лимит ссылки " + display(link) + " изменён: " + newLimit + ".");
        if (link.isExhausted()) {
            text.append('\n').append(limitExhausted(link));
        }

        return ServiceResult.ok(text.toString());
    }

    public synchronized ServiceResult delete(UUID userId, String rawCode) {
        String code = extractCode(rawCode);
        if (code == null) {
            return ServiceResult.fail("Укажите код ссылки. Пример: delete 7o7Ay6");
        }

        ShortLink link = store.findLink(code).orElse(null);
        if (link == null) {
            return ServiceResult.fail("Ссылка не найдена.");
        }

        if (!link.getOwnerId().equals(userId)) {
            return ServiceResult.fail("Удалить ссылку может только её владелец.");
        }

        if (link.isExpired(Instant.now())) {
            return removeExpired(link);
        }

        store.deleteLink(link.getCode());

        return ServiceResult.ok("Ссылка " + display(link) + " удалена.");
    }

    public synchronized List<String> purgeExpired() {
        List<String> removed = new ArrayList<>();
        for (ShortLink link : store.expired(Instant.now())) {
            store.deleteLink(link.getCode());
            removed.add(expiredText(link));
        }

        return removed;
    }

    public synchronized boolean userExists(UUID userId) {
        return store.hasUser(userId);
    }

    private ServiceResult removeExpired(ShortLink link) {
        store.deleteLink(link.getCode());

        return ServiceResult.fail(expiredText(link));
    }

    private String uniqueCode() {
        while (true) {
            StringBuilder candidate = new StringBuilder();
            for (int index = 0; index < config.getCodeLength(); index++) {
                candidate.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }

            String code = candidate.toString();
            if (!store.hasCode(code)) {
                return code;
            }
        }
    }

    private String validateUrl(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException exception) {
            return "Некорректный адрес. Нужен http или https с именем сайта.";
        }

        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            return "Нужен адрес http или https. Пример: shorten https://yandex.ru";
        }

        if (uri.getHost() == null || uri.getHost().isBlank()) {
            return "В адресе нет имени сайта. Пример: shorten https://yandex.ru";
        }

        return null;
    }

    private String extractCode(String rawCode) {
        String value = rawCode.strip();

        int slash = value.lastIndexOf('/');
        if (slash >= 0) {
            value = value.substring(slash + 1);
        }

        if (value.isBlank()) {
            return null;
        }

        return value;
    }

    private String linkText(ShortLink link, boolean list) {
        if (list) {
            return display(link) + "\n"
                    + "  " + link.getOriginalUrl() + "\n"
                    + "  Переходы: " + link.getClicks() + " из " + link.getClickLimit() + "\n"
                    + "  Действует до: " + TIME.format(link.getExpiresAt());
        }

        return "Короткая ссылка: " + display(link) + "\n"
                + "Исходный адрес: " + link.getOriginalUrl() + "\n"
                + "Лимит переходов: " + link.getClickLimit() + "\n"
                + "Действует до: " + TIME.format(link.getExpiresAt());
    }

    private String display(ShortLink link) {
        return config.getPublicHost() + "/" + link.getCode();
    }

    private String limitExhausted(ShortLink link) {
        return "Лимит переходов по " + display(link) + " исчерпан. Ссылка недоступна.";
    }

    private String expiredText(ShortLink link) {
        return "Срок жизни " + display(link) + " истёк. Ссылка удалена.";
    }
}
