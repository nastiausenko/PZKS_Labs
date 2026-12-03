package dev.nastiausenko.lab5.console;

import dev.nastiausenko.lab5.graph.OperationType;
import dev.nastiausenko.lab5.config.SystemConfig;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Scanner;

public class SystemConfigConsole {
    private final PrintStream out;

    public SystemConfigConsole(PrintStream out) {
        this.out = out;
    }

    public void printConfig(SystemConfig config) {
        out.println("\nПоточна конфігурація векторної системи:");
        out.printf("%-10s %12s %20s%n", "Операція", "Блоків", "Тривалість, такти");
        for (OperationType type : OperationType.values()) {
            out.printf("%-10s %12d %20d%n", type.getSymbol(), config.getUnitCount(type), config.getDuration(type));
        }
        out.println("Усього блоків: " + config.getTotalUnitCount());
    }

    public SystemConfig configure(Scanner scanner, SystemConfig current) {
        printConfig(current);
        out.println("\nВведіть налаштування для кожної операції.");
        out.println("Enter — залишити поточне значення; :cancel — скасувати всі зміни.");

        EnumMap<OperationType, Integer> counts = new EnumMap<>(OperationType.class);
        EnumMap<OperationType, Integer> durations = new EnumMap<>(OperationType.class);

        for (OperationType type : OperationType.values()) {
            Integer count = readValue(scanner, type.getSymbol() + " Кількість блоків",
                    current.getUnitCount(type), 0);
            if (count == null) {
                return cancel(current);
            }
            Integer duration = readValue(scanner, type.getSymbol() + " Тривалість, такти",
                    current.getDuration(type), type.minimumDuration());
            if (duration == null) {
                return cancel(current);
            }
            counts.put(type, count);
            durations.put(type, duration);
        }

        try {
            SystemConfig configured = new SystemConfig(counts, durations);
            out.println("Налаштування системи збережено для поточного запуску.");
            printConfig(configured);
            return configured;
        } catch (IllegalArgumentException exception) {
            out.println("Помилка конфігурації: " + exception.getMessage());
            out.println("Конфігурацію не змінено.");
            return current;
        }
    }

    public void edit(String command, SystemConfig config) {
        String[] parts = command.split("\\s+");
        if (parts.length != 4) {
            out.println("Формат команди: :config <блок> <count|duration> <число>");
            return;
        }

        try {
            OperationType type = Arrays.stream(OperationType.values())
                    .filter(candidate -> candidate.getUnitPrefix().equalsIgnoreCase(parts[1]))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Оберіть блок ADD, SUB, MUL, DIV або FUNC"));
            int value = Integer.parseInt(parts[3]);
            switch (parts[2]) {
                case "count" -> config.setUnitCount(type, value);
                case "duration" -> config.setDuration(type, value);
                default -> throw new IllegalArgumentException("Оберіть параметр count або duration");
            }
            printConfig(config);
        } catch (NumberFormatException exception) {
            out.println("Введіть ціле число в межах типу int.");
        } catch (IllegalArgumentException exception) {
            out.println("Помилка конфігурації: " + exception.getMessage());
        }
    }

    private Integer readValue(Scanner scanner, String prompt, int current, int minimum) {
        while (true) {
            out.printf("%s [%d]: ", prompt, current);
            if (!scanner.hasNextLine()) {
                return null;
            }
            String input = scanner.nextLine().trim();
            if (input.equals(":cancel")) {
                return null;
            }
            if (input.isEmpty()) {
                return current;
            }
            try {
                int value = Integer.parseInt(input);
                if (value >= minimum) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
            }
            out.println(minimum == 0
                    ? "Введіть ціле невід'ємне число."
                    : "Введіть ціле додатне число для тривалості операції.");
        }
    }

    private SystemConfig cancel(SystemConfig current) {
        out.println("Налаштування скасовано. Конфігурацію не змінено.");
        return current;
    }

    public void printHelp() {
        out.println("""
                Команди:
                  :config — налаштувати кількості блоків і тривалості операцій
                  :config func count 2 — змінити кількість блоків FUNC
                  :config func duration 3 — змінити спільну тривалість функцій
                  :system — показати поточну конфігурацію
                  :reset  — відновити конфігурацію варіанта 84
                  :help   — показати команди
                  exit    — завершити програму
                Для обробки виразу введіть його окремим рядком.
                """);
    }
}
