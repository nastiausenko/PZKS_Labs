package dev.nastiausenko.expression;

import dev.nastiausenko.lab1.lexer.Token;
import dev.nastiausenko.lab1.lexer.TokenType;

import java.util.List;

public class ExpressionParser {
    private final List<Token> tokens;
    private int position;

    public ExpressionParser(List<Token> tokens) {
        this.tokens = tokens;
        this.position = 0;
    }

    public ExpressionNode parse() {
        ExpressionNode root = parseExpression();

        if (currentToken().type() != TokenType.END) {
            throw new IllegalArgumentException(
                    "Неочікуваний токен '" + currentToken().value() + "' на позиції " + currentToken().position()
            );
        }

        return root;
    }

    private ExpressionNode parseExpression() {
        ExpressionNode left = parseTerm();

        while (match(TokenType.PLUS) || match(TokenType.MINUS)) {
            Token operator = previousToken();
            ExpressionNode right = parseTerm();

            left = new ExpressionNode(
                    operator.type(),
                    operator.value(),
                    operator.position(),
                    left,
                    right
            );
        }

        return left;
    }

    private ExpressionNode parseTerm() {
        ExpressionNode left = parseUnary();

        while (match(TokenType.MULTIPLY) || match(TokenType.DIVIDE)) {
            Token operator = previousToken();
            ExpressionNode right = parseUnary();

            left = new ExpressionNode(
                    operator.type(),
                    operator.value(),
                    operator.position(),
                    left,
                    right
            );
        }

        return left;
    }

    private ExpressionNode parseUnary() {
        if (match(TokenType.MINUS)) {
            Token operator = previousToken();
            ExpressionNode operand = parseUnary();

            return new ExpressionNode(TokenType.MINUS, "unary-", operator.position(), operand);
        }

        return parsePrimary();
    }

    private ExpressionNode parsePrimary() {
        if (match(TokenType.NUMBER) || match(TokenType.IDENTIFIER) || match(TokenType.CONSTANT)) {
            Token token = previousToken();

            return new ExpressionNode(
                    token.type(),
                    token.value(),
                    token.position()
            );
        }

        if (match(TokenType.LEFT_PAREN)) {
            ExpressionNode node = parseExpression();
            consume(TokenType.RIGHT_PAREN, "Очікувалася закриваюча дужка ')'.");
            return node;
        }

        if (match(TokenType.FUNCTION)) {
            Token function = previousToken();

            consume(TokenType.LEFT_PAREN, "Після функції '" + function.value() + "' очікувалася відкриваюча дужка '('.");

            ExpressionNode node = new ExpressionNode(
                    TokenType.FUNCTION,
                    function.value(),
                    function.position()
            );

            do {
                node.addChild(parseExpression());
            } while (match(TokenType.COMMA));

            consume(TokenType.RIGHT_PAREN, "Очікувалася закриваюча дужка ')'.");

            return node;
        }

        throw new IllegalArgumentException("Неочікуваний токен '" + currentToken().value() + "' на позиції " + currentToken().position());
    }

    private boolean match(TokenType type) {
        if (currentToken().type() != type) {
            return false;
        }

        position++;
        return true;
    }

    private void consume(TokenType type, String message) {
        if (!match(type)) {
            throw new IllegalArgumentException(message + " Позиція: " + currentToken().position());
        }
    }

    private Token currentToken() {
        return tokens.get(position);
    }

    private Token previousToken() {
        return tokens.get(position - 1);
    }
}