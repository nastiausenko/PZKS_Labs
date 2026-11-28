package dev.nastiausenko.lab1.syntax;

public class SyntaxError {
    private final String error;
    private final int position;

    public SyntaxError(String error, int position) {
        this.error = error;
        this.position = position;
    }

    public String getError() {
        return error;
    }

    public int getPosition() {
        return position;
    }

    @Override
    public String toString() {
        return "Позиція " + position + ": " + error;
    }
}
