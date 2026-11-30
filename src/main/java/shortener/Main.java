package shortener;

import shortener.cli.CommandLoop;
import shortener.cli.CommandResult;
import shortener.config.AppConfig;
import shortener.service.LinkService;
import shortener.storage.MemoryLinkStore;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Scanner;

public final class Main {
    public static void main(String[] args) {
        try {
            AppConfig config = AppConfig.load(Path.of("application.properties"));
            LinkService service = new LinkService(new MemoryLinkStore(), config);
            startCleanup(service, config);
            run(new CommandLoop(service, config));
        } catch (IllegalArgumentException exception) {
            System.err.println(exception.getMessage());
        }
    }

    private static void startCleanup(LinkService service, AppConfig config) {
        Thread cleaner = new Thread(() -> {
            while (true) {
                for (String notice : service.purgeExpired()) {
                    System.out.println(notice);
                }

                try {
                    Thread.sleep(config.getCleanupPeriodSeconds() * 1000L);
                } catch (InterruptedException exception) {
                    return;
                }
            }
        });
        cleaner.setDaemon(true);
        cleaner.start();
    }

    private static void run(CommandLoop loop) {
        System.out.println("Сокращение ссылок. Введите help, чтобы увидеть команды.");
        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);

        while (true) {
            System.out.print("> ");

            if (!scanner.hasNextLine()) {
                System.out.println();

                return;
            }

            CommandResult result = loop.execute(scanner.nextLine());
            if (!result.text().isEmpty()) {
                System.out.println(result.text());
            }

            if (result.exit()) {
                return;
            }
        }
    }

    private Main() {
    }
}
