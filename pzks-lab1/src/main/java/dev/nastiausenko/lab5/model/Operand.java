package dev.nastiausenko.lab5.model;

public sealed interface Operand {
    String text();

    record Value(String value) implements Operand {
        public Value {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("Значення операнда не задано");
            }
        }

        @Override
        public String text() {
            return value;
        }
    }

    record Result(int operationId) implements Operand {
        public Result {
            if (operationId < 1) {
                throw new IllegalArgumentException("Ідентифікатор операції має бути додатним");
            }
        }

        @Override
        public String text() {
            return Operation.label(operationId);
        }
    }
}
