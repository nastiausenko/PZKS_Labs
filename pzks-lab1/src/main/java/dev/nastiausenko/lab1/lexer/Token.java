package dev.nastiausenko.lab1.lexer;

public record Token(TokenType type, String value, int position) {

    @Override
    public String toString() {
        return type + "('" + value + "')";
    }
}
