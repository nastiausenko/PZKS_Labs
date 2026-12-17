package dev.nastiausenko;

import dev.nastiausenko.lab1.lexer.Lexer;
import dev.nastiausenko.lab1.lexer.LexicalError;
import dev.nastiausenko.lab1.lexer.Token;
import dev.nastiausenko.lab1.lexer.TokenType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LexerTests {

    private final Lexer lexer = new Lexer();

    @Test
    void shouldRecognizeNumbers() {
        List<Token> tokens = lexer.tokenize("0 12 3.14 0.5 123.456");

        assertEquals(5, tokens.size() - 1);

        assertEquals(TokenType.NUMBER, tokens.get(0).type());
        assertEquals("0", tokens.get(0).value());

        assertEquals(TokenType.NUMBER, tokens.get(1).type());
        assertEquals("12", tokens.get(1).value());

        assertEquals(TokenType.NUMBER, tokens.get(2).type());
        assertEquals("3.14", tokens.get(2).value());

        assertEquals(TokenType.NUMBER, tokens.get(3).type());
        assertEquals("0.5", tokens.get(3).value());

        assertEquals(TokenType.NUMBER, tokens.get(4).type());
        assertEquals("123.456", tokens.get(4).value());
    }

    @Test
    void shouldRecognizeIdentifiers() {
        List<Token> tokens = lexer.tokenize("x abc a1 test_123");

        assertEquals(TokenType.IDENTIFIER, tokens.get(0).type());
        assertEquals("x", tokens.get(0).value());

        assertEquals(TokenType.IDENTIFIER, tokens.get(1).type());
        assertEquals("abc", tokens.get(1).value());

        assertEquals(TokenType.IDENTIFIER, tokens.get(2).type());
        assertEquals("a1", tokens.get(2).value());

        assertEquals(TokenType.IDENTIFIER, tokens.get(3).type());
        assertEquals("test_123", tokens.get(3).value());
    }

    @Test
    void shouldRecognizeOperatorsAndParentheses() {
        List<Token> tokens = lexer.tokenize("a+b-c*d/e");

        assertEquals(TokenType.IDENTIFIER, tokens.get(0).type());
        assertEquals(TokenType.PLUS, tokens.get(1).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(2).type());
        assertEquals(TokenType.MINUS, tokens.get(3).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(4).type());
        assertEquals(TokenType.MULTIPLY, tokens.get(5).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(6).type());
        assertEquals(TokenType.DIVIDE, tokens.get(7).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(8).type());
    }

    @Test
    void shouldRecognizeFunctions() {
        List<Token> tokens = lexer.tokenize(
                "sin(x) cos(x) tan(x) sqrt(x) abs(x) log(x) ln(x) exp(x) pow(x,y)"
        );

        assertEquals(TokenType.FUNCTION, tokens.get(0).type());
        assertEquals("sin", tokens.get(0).value());

        assertEquals(TokenType.FUNCTION, tokens.get(4).type());
        assertEquals("cos", tokens.get(4).value());

        assertEquals(TokenType.FUNCTION, tokens.get(8).type());
        assertEquals("tan", tokens.get(8).value());

        assertEquals(TokenType.FUNCTION, tokens.get(12).type());
        assertEquals("sqrt", tokens.get(12).value());

        assertEquals(TokenType.FUNCTION, tokens.get(16).type());
        assertEquals("abs", tokens.get(16).value());

        assertEquals(TokenType.FUNCTION, tokens.get(20).type());
        assertEquals("log", tokens.get(20).value());

        assertEquals(TokenType.FUNCTION, tokens.get(24).type());
        assertEquals("ln", tokens.get(24).value());

        assertEquals(TokenType.FUNCTION, tokens.get(28).type());
        assertEquals("exp", tokens.get(28).value());

        assertEquals(TokenType.FUNCTION, tokens.get(32).type());
        assertEquals("pow", tokens.get(32).value());
    }

    @Test
    void shouldRecognizeCustomFunctions() {
        List<Token> tokens = lexer.tokenize("f1(x) f2(x,y) f123(a,b)");

        assertEquals(TokenType.FUNCTION, tokens.get(0).type());
        assertEquals("f1", tokens.get(0).value());

        assertEquals(TokenType.FUNCTION, tokens.get(4).type());
        assertEquals("f2", tokens.get(4).value());

        assertEquals(TokenType.FUNCTION, tokens.get(10).type());
        assertEquals("f123", tokens.get(10).value());
    }

    @Test
    void shouldRecognizeConstants() {
        List<Token> tokens = lexer.tokenize("PI + E");

        assertEquals(TokenType.CONSTANT, tokens.get(0).type());
        assertEquals("PI", tokens.get(0).value());

        assertEquals(TokenType.CONSTANT, tokens.get(2).type());
        assertEquals("E", tokens.get(2).value());
    }

    @Test
    void shouldRecognizeComma() {
        List<Token> tokens = lexer.tokenize("pow(x, 2)");

        assertEquals(TokenType.COMMA, tokens.get(3).type());
        assertEquals(",", tokens.get(3).value());
    }

    @Test
    void shouldIgnoreSpaces() {
        List<Token> tokens = lexer.tokenize("  x +  2.5 ");

        assertEquals(TokenType.IDENTIFIER, tokens.get(0).type());
        assertEquals(TokenType.PLUS, tokens.get(1).type());
        assertEquals(TokenType.NUMBER, tokens.get(2).type());
        assertEquals("2.5", tokens.get(2).value());
    }

    @Test
    void shouldReportUnknownCharacters() {
        lexer.tokenize("x + a%");

        List<LexicalError> errors = lexer.getErrors();

        assertEquals(1, errors.size());
        assertEquals(5, errors.get(0).position());
        assertTrue(errors.get(0).error().contains("Невідомий символ"));
    }

    @Test
    void shouldReportMultipleUnknownCharacters() {
        lexer.tokenize("a@b#c$");

        List<LexicalError> errors = lexer.getErrors();

        assertEquals(3, errors.size());

        assertEquals(1, errors.get(0).position());
        assertEquals(3, errors.get(1).position());
        assertEquals(5, errors.get(2).position());
    }

    @Test
    void shouldClearErrorsBeforeEachTokenization() {
        lexer.tokenize("x%");
        assertFalse(lexer.getErrors().isEmpty());

        lexer.tokenize("x + 1");

        assertTrue(lexer.getErrors().isEmpty());
    }

    @Test
    void shouldAddEndToken() {
        List<Token> tokens = lexer.tokenize("x + 1");

        Token endToken = tokens.get(tokens.size() - 1);

        assertEquals(TokenType.END, endToken.type());
    }

    @Test
    void shouldAcceptComplexExpression() {
        List<Token> tokens = lexer.tokenize("sqrt(pow(x + f1(y), 2) + sin(z)) / PI");

        assertTrue(lexer.getErrors().isEmpty());
        assertEquals(TokenType.END, tokens.get(tokens.size() - 1).type());
    }
}
