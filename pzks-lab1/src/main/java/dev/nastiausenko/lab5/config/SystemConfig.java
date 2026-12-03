package dev.nastiausenko.lab5.config;

import dev.nastiausenko.lab5.graph.OperationType;
import dev.nastiausenko.lab5.simulation.OperationUnit;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class SystemConfig {
    private final EnumMap<OperationType, Integer> unitCounts = new EnumMap<>(OperationType.class);
    private final EnumMap<OperationType, Integer> durations = new EnumMap<>(OperationType.class);

    public SystemConfig() {
        this(
                Map.of(
                        OperationType.ADDITION, 2,
                        OperationType.SUBTRACTION, 1,
                        OperationType.MULTIPLICATION, 2,
                        OperationType.DIVISION, 1
                ),

                Map.of(
                        OperationType.ADDITION, 1,
                        OperationType.SUBTRACTION, 1,
                        OperationType.MULTIPLICATION, 2,
                        OperationType.DIVISION, 4
                )
        );
    }

    public SystemConfig(Map<OperationType, Integer> unitCounts, Map<OperationType, Integer> durations) {
        if (unitCounts == null || durations == null) {
            throw new IllegalArgumentException("Необхідно задати кількості блоків і тривалості операцій");
        }

        for (OperationType type : OperationType.values()) {
            Integer count = unitCounts.get(type);
            Integer duration = durations.get(type);

            if (count == null || count < 0) {
                throw new IllegalArgumentException("Кількість блоків для " + type.getSymbol()
                        + " має бути невід'ємним числом");
            }
            if (duration == null || duration < 1) {
                throw new IllegalArgumentException("Тривалість операції " + type.getSymbol()
                        + " має бути додатним числом");
            }

            this.unitCounts.put(type, count);
            this.durations.put(type, duration);
        }

        validateTotalUnitCount(this.unitCounts.values().stream().mapToLong(Integer::longValue).sum());
    }

    public int getUnitCount(OperationType type) {
        validateType(type);
        return unitCounts.get(type);
    }

    public void setUnitCount(OperationType type, int count) {
        validateType(type);
        if (count < 0) {
            throw new IllegalArgumentException("Кількість операційних блоків не може бути від'ємною");
        }

        long total = (long) getTotalUnitCount() - unitCounts.get(type) + count;
        validateTotalUnitCount(total);
        unitCounts.put(type, count);
    }

    public int getDuration(OperationType type) {
        validateType(type);
        return durations.get(type);
    }

    public void setDuration(OperationType type, int duration) {
        validateType(type);
        if (duration < 1) {
            throw new IllegalArgumentException("Тривалість операції має бути додатною");
        }
        durations.put(type, duration);
    }

    public int getTotalUnitCount() {
        return unitCounts.values().stream().mapToInt(Integer::intValue).sum();
    }

    public List<OperationUnit> createUnits() {
        List<OperationUnit> units = new ArrayList<>();

        for (OperationType type : OperationType.values()) {
            for (int number = 0; number < unitCounts.get(type); number++) {
                units.add(new OperationUnit(type, number + 1, durations.get(type)));
            }
        }

        return List.copyOf(units);
    }

    private static void validateType(OperationType type) {
        if (type == null) {
            throw new IllegalArgumentException("Тип операції не задано");
        }
    }

    private static void validateTotalUnitCount(long total) {
        if (total == 0) {
            throw new IllegalArgumentException("Система має містити хоча б один операційний блок");
        }
        if (total > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Загальна кількість операційних блоків перевищує допустиме значення");
        }
    }
}
