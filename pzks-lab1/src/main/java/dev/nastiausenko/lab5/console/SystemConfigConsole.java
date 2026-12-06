package dev.nastiausenko.lab5.console;

import dev.nastiausenko.console.ConsoleLayout;
import dev.nastiausenko.console.ConsoleStyle;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.OperationType;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Scanner;

public final class SystemConfigConsole {
    private static final String CANCEL_COMMAND = ":cancel";
    private final ConsoleLayout layout = new ConsoleLayout();

    private final PrintStream out;

    public SystemConfigConsole(PrintStream out) {
        this.out = out;
    }

    public void printConfig(SystemConfig config) {
        layout.heading("Поточна конфігурація векторної системи:", out);
        List<List<String>> rows = Arrays.stream(OperationType.values())
                .map(type -> List.of(type.getSymbol(), Integer.toString(config.getUnitCount(type)),
                        Integer.toString(config.getDuration(type))))
                .toList();
        layout.printTable(List.of("Операція", "Блоків", "Тривалість, такти"), rows, 1, out);

        out.println("Усього блоків: " + config.getTotalUnitCount());
    }

    public SystemConfig configure(Scanner scanner, SystemConfig current) {
        printConfig(current);

        out.println("\nВведіть налаштування для кожної операції.");
        out.println("Enter — залишити поточне значення; :cancel — скасувати всі зміни.");

        EnumMap<OperationType, Integer> counts = new EnumMap<>(OperationType.class);
        EnumMap<OperationType, Integer> durations = new EnumMap<>(OperationType.class);

        for (OperationType type : OperationType.values()) {
            String symbol = type.getSymbol();

            Integer count = readValue(scanner, symbol + " Кількість блоків", current.getUnitCount(type), 0);
            if (count == null) {
                return cancel(current);
            }

            Integer duration = readValue(scanner, symbol + " Тривалість, такти",
                    current.getDuration(type), type.minimumDuration());

            if (duration == null) {
                return cancel(current);
            }

            counts.put(type, count);
            durations.put(type, duration);
        }

        return applyConfiguration(counts, durations, current);
    }

    private SystemConfig applyConfiguration(EnumMap<OperationType, Integer> counts,
                                            EnumMap<OperationType, Integer> durations, SystemConfig current) {
        try {
            SystemConfig configured = new SystemConfig(counts, durations);

            out.println("Налаштування системи збережено для поточного запуску.");
            printConfig(configured);

            return configured;
        } catch (IllegalArgumentException exception) {
            out.println(layout.style("Помилка конфігурації: " + exception.getMessage(), ConsoleStyle.ERROR));
            out.println("Конфігурацію не змінено.");

            return current;
        }
    }

    public void edit(String command, SystemConfig config) {
        String[] parts = command.trim().split("\\s+");

        if (parts.length != 4) {
            out.println("Формат команди: :config <блок> <count|duration> <число>");
            return;
        }

        try {
            OperationType type = findOperationType(parts[1]);
            int value = Integer.parseInt(parts[3]);

            updateParameter(config, type, parts[2], value);
            printConfig(config);
        } catch (NumberFormatException exception) {
            out.println(layout.style("Введіть ціле число в межах типу int.", ConsoleStyle.ERROR));
        } catch (IllegalArgumentException exception) {
            out.println(layout.style("Помилка конфігурації: " + exception.getMessage(), ConsoleStyle.ERROR));
        }
    }

    private OperationType findOperationType(String prefix) {
        return Arrays.stream(OperationType.values())
                .filter(type -> type.getUnitPrefix().equalsIgnoreCase(prefix))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Оберіть блок ADD, SUB, MUL, DIV або FUNC"));
    }

    private void updateParameter(SystemConfig config, OperationType type, String parameter, int value) {
        switch (parameter) {
            case "count" -> config.setUnitCount(type, value);
            case "duration" -> config.setDuration(type, value);
            default -> throw new IllegalArgumentException("Оберіть параметр count або duration");
        }
    }

    private Integer readValue(Scanner scanner, String prompt, int current, int minimum) {
        while (true) {
            out.printf("%s [%d]: ", prompt, current);

            if (!scanner.hasNextLine()) {
                return null;
            }

            String input = scanner.nextLine().trim();

            if (input.equals(CANCEL_COMMAND)) {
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
                // Некоректне введення: повторити запит.
            }

            printValidationError(minimum);
        }
    }

    private void printValidationError(int minimum) {
        if (minimum == 0) {
            out.println("Введіть ціле невід'ємне число.");
        } else if (minimum == 1) {
            out.println("Введіть ціле додатне число для тривалості операції.");
        } else {
            out.println("Введіть ціле число, не менше за " + minimum + ".");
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