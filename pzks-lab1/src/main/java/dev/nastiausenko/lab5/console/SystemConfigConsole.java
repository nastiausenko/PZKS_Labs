package dev.nastiausenko.lab5.console;

import dev.nastiausenko.lab5.graph.OperationType;
import dev.nastiausenko.lab5.config.SystemConfig;

import java.io.PrintStream;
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
                    current.getDuration(type), 1);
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
                    ? "Введіть ціле невід'ємне число для кількості блоків."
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
                  :system — показати поточну конфігурацію
                  :reset  — відновити конфігурацію варіанта 84
                  :help   — показати команди
                  exit    — завершити програму
                Для обробки виразу введіть його окремим рядком.
                """);
    }
}
