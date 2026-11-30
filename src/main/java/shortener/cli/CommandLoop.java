package shortener.cli;

import shortener.config.AppConfig;
import shortener.service.LinkService;
import shortener.service.ServiceResult;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public final class CommandLoop {
    private static final String HELP = """
            Команды:
              help
              shorten <адрес> [лимит]
              links
              open <код>
              limit <код> <лимит>
              delete <код>
              new
              switch <uuid>
              whoami
              exit

            Адрес должен начинаться с http:// или https://.
            Лимит - целое число больше нуля.
            Срок жизни ссылки задаётся в application.properties и командой не меняется.
            """.strip();

    private final LinkService service;
    private final int defaultClickLimit;
    private UUID currentUser;

    public CommandLoop(LinkService service, AppConfig config) {
        this.service = service;
        this.defaultClickLimit = config.getDefaultClickLimit();
    }

    public CommandResult execute(String line) {
        if (line.isBlank()) {
            return CommandResult.message("Пустая команда. Введите help.");
        }

        List<String> tokens = Arrays.asList(line.strip().split("\\s+"));
        String command = tokens.get(0);

        return switch (command) {
            case "help" -> help(tokens);
            case "shorten" -> shorten(tokens);
            case "links" -> links(tokens);
            case "open" -> open(tokens);
            case "limit" -> limit(tokens);
            case "delete" -> delete(tokens);
            case "new" -> startNew(tokens);
            case "switch" -> switchUser(tokens);
            case "whoami" -> whoami(tokens);
            case "exit" -> exit(tokens);
            default -> CommandResult.message("Неизвестная команда: " + command + ". Введите help.");
        };
    }

    private CommandResult help(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("help");
        }

        return CommandResult.message(HELP);
    }

    private CommandResult shorten(List<String> tokens) {
        if (tokens.size() < 2 || tokens.size() > 3) {
            return usage("shorten https://yandex.ru 5");
        }

        int limit = defaultClickLimit;
        if (tokens.size() == 3) {
            Integer parsed = parseLimit(tokens.get(2));
            if (parsed == null) {
                return CommandResult.message("Лимит должен быть целым числом. "
                        + "Пример: shorten https://yandex.ru 5");
            }

            limit = parsed;
        }

        ServiceResult result = service.shorten(currentUser, tokens.get(1), limit);

        if (result.isSuccess()) {
            currentUser = result.getUserId();
        }

        return CommandResult.message(result.getMessage());
    }

    private CommandResult links(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("links");
        }

        if (currentUser == null) {
            return CommandResult.message("Сначала создайте ссылку командой shorten или вернитесь командой switch.");
        }

        return CommandResult.message(service.links(currentUser).getMessage());
    }

    private CommandResult open(List<String> tokens) {
        if (tokens.size() != 2) {
            return usage("open 7o7Ay6");
        }

        return CommandResult.message(service.open(tokens.get(1)).getMessage());
    }

    private CommandResult limit(List<String> tokens) {
        if (tokens.size() != 3) {
            return usage("limit 7o7Ay6 10");
        }

        if (currentUser == null) {
            return CommandResult.message("Сначала создайте ссылку командой shorten или вернитесь командой switch.");
        }

        Integer limit = parseLimit(tokens.get(2));
        if (limit == null) {
            return CommandResult.message("Лимит должен быть целым числом. Пример: limit 7o7Ay6 10");
        }

        return CommandResult.message(service.updateLimit(currentUser, tokens.get(1), limit).getMessage());
    }

    private CommandResult delete(List<String> tokens) {
        if (tokens.size() != 2) {
            return usage("delete 7o7Ay6");
        }

        if (currentUser == null) {
            return CommandResult.message("Сначала создайте ссылку командой shorten или вернитесь командой switch.");
        }

        return CommandResult.message(service.delete(currentUser, tokens.get(1)).getMessage());
    }

    private CommandResult startNew(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("new");
        }

        currentUser = null;

        return CommandResult.message("Сессия сброшена. Следующая команда shorten создаст нового пользователя.");
    }

    private CommandResult switchUser(List<String> tokens) {
        if (tokens.size() != 2) {
            return usage("switch 46d51954-2211-4310-bbbe-93dbdf365594");
        }

        UUID userId;
        try {
            userId = UUID.fromString(tokens.get(1));
        } catch (IllegalArgumentException exception) {
            return CommandResult.message("Некорректный идентификатор. "
                    + "Пример: switch 46d51954-2211-4310-bbbe-93dbdf365594");
        }

        if (!service.userExists(userId)) {
            return CommandResult.message("Пользователь с таким идентификатором не найден.");
        }

        currentUser = userId;

        return CommandResult.message("Текущий пользователь: " + userId);
    }

    private CommandResult whoami(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("whoami");
        }

        if (currentUser == null) {
            return CommandResult.message("Пользователь ещё не создан. Команда shorten выдаст идентификатор.");
        }

        return CommandResult.message("Ваш идентификатор: " + currentUser);
    }

    private CommandResult exit(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("exit");
        }

        return CommandResult.exit("До свидания.");
    }

    private Integer parseLimit(String token) {
        try {
            return Integer.valueOf(token);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private CommandResult usage(String example) {
        return CommandResult.message("Неверное число аргументов. Пример: " + example);
    }
}
