import java.util.List;

public class Parser {
    private List<Token> tokens;
    private int pos;
    private ValidationResult result;

    public SelectStatement parse(List<Token> tokens, ValidationResult result) {
        this.tokens = tokens;
        this.pos = 0;
        this.result = result;
        SelectStatement statement = new SelectStatement();
        expect(TokenType.SELECT, "SYNTACTIC_EXPECTED_SELECT");
        parseColumns(statement);
        expect(TokenType.FROM, "SYNTACTIC_EXPECTED_FROM");
        Token table = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_TABLE");
        if (table != null) statement.table = table.lexeme;

        if (match(TokenType.WHERE)) {
            statement.where = parseConditionChain();
        }

        if (check(TokenType.SEMICOLON)) advance();
        if (!check(TokenType.EOF)) {
            result.diagnostics.add(new Diagnostic("SYNTACTIC_UNEXPECTED_TOKEN", "Token inesperado: " + current().lexeme, current().span));
        }
        return statement;
    }

    private ConditionChain parseConditionChain() {
        ConditionChain chain = new ConditionChain();
        WhereCondition first = parseCondition();
        if (first == null) return chain;
        chain.conditions.add(first);

        while (check(TokenType.AND) || check(TokenType.OR)) {
            String connector = current().lexeme.toUpperCase();
            advance();
            chain.connectors.add(connector);
            WhereCondition next = parseCondition();
            if (next == null) break;
            chain.conditions.add(next);
        }
        return chain;
    }

    private WhereCondition parseCondition() {
        // Expect column identifier
        if (!check(TokenType.IDENTIFIER)) {
            result.diagnostics.add(new Diagnostic(
                "SYNTACTIC_EXPECTED_WHERE_OPERAND",
                "Se esperaba columna en condición WHERE",
                current().span));
            return null;
        }
        Token colToken = advance();
        SourceSpan columnSpan = colToken.span;

        // Expect operator
        if (!isOperator(current().type)) {
            result.diagnostics.add(new Diagnostic(
                "SYNTACTIC_EXPECTED_WHERE_OPERAND",
                "Se esperaba operador en condición WHERE",
                current().span));
            return null;
        }
        Token opToken = advance();
        SourceSpan operatorSpan = opToken.span;
        String operator = opToken.lexeme;

        // Expect literal
        Token litToken = current();
        LiteralType litType;
        if (check(TokenType.NUMBER)) {
            litType = LiteralType.NUMBER;
        } else if (check(TokenType.STRING)) {
            litType = LiteralType.STRING;
        } else if (check(TokenType.TRUE) || check(TokenType.FALSE)) {
            litType = LiteralType.BOOLEAN;
        } else {
            result.diagnostics.add(new Diagnostic(
                "SYNTACTIC_EXPECTED_WHERE_OPERAND",
                "Se esperaba literal en condición WHERE",
                current().span));
            return null;
        }
        advance();
        SourceSpan literalSpan = litToken.span;

        return new WhereCondition(
            colToken.lexeme, operator, litToken.lexeme, litType,
            columnSpan, operatorSpan, literalSpan);
    }

    private boolean isOperator(TokenType t) {
        return t == TokenType.EQUAL || t == TokenType.GREATER || t == TokenType.LESS
            || t == TokenType.GREATER_EQUAL || t == TokenType.LESS_EQUAL || t == TokenType.NOT_EQUAL;
    }

    private void parseColumns(SelectStatement statement) {
        if (match(TokenType.STAR)) {
            statement.columns.add("*");
            return;
        }
        Token first = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_COLUMN");
        if (first != null) statement.columns.add(first.lexeme);
        while (match(TokenType.COMMA)) {
            Token next = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_COLUMN");
            if (next != null) statement.columns.add(next.lexeme);
        }
    }

    private Token expect(TokenType type, String code) {
        if (check(type)) return advance();
        result.diagnostics.add(new Diagnostic(code, "Se esperaba " + type + " y se encontró " + current().type, current().span));
        return null;
    }

    private boolean match(TokenType type) { if (check(type)) { advance(); return true; } return false; }
    private boolean check(TokenType type) { return current().type == type; }
    private Token current() { return tokens.get(pos); }
    private Token advance() { return tokens.get(pos++); }
}
