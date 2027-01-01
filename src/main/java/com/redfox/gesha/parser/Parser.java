package com.redfox.gesha.parser;

import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;
import com.redfox.gesha.ast.Program;
import com.redfox.gesha.ast.Stmt;
import com.redfox.gesha.parser.statics.ParserStatics;
import com.redfox.gesha.tokenizer.Token;
import com.redfox.gesha.tokenizer.TokenType;
import lombok.Getter;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

public class Parser {
    @Getter
    private final List<Token> tokens;

    private int current = 0;

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    public Program parseProgram() {
        Program program = new Program(parseClass());
        consume(TokenType.END, basicExpectComplexError("End of file"));
        return program;
    }

    public Decl.ClassDecl parseClass() {
        Decl.ClassType classType = null;
        String className;
        List<Decl.FunctionDecl> functionDecls;
        int line = peek().getLine();
        if (check(TokenType.KEYWORD)) {
            if (ParserStatics.classDeclKeywords().contains(peek().getLexeme())) {
                classType = Decl.ClassType.getClassTypeForLexeme(advance().getLexeme());
            }
        }

        if (classType == null) throw new ParserException(basicExpectComplexError("class keyword [module]"));

        if (check(TokenType.KEYWORD)) {
            throw new ParserException(
                    complexShouldBeError("Class name may not be keyword. Found '" + peek().getLexeme() + "'")
            );
        }
        className = consume(TokenType.IDENTIFIER, basicExpectComplexError("<class name>")).getLexeme();
        functionDecls = parseClassBlock();

        return new Decl.ClassDecl(classType, className, functionDecls, line);
    }

    public List<Decl.FunctionDecl> parseClassBlock() {
        List<Decl.FunctionDecl> functionDecls = new ArrayList<>();
        consumeCharSeq(TokenType.LEFT_CP, "{");

        while (check(TokenType.KEYWORD)) {
            if (ParserStatics.functionAccScopeKeywords().contains(peek().getLexeme())) {
                functionDecls.add(parseFunction(Decl.Scope.getScopeForLexeme(advance().getLexeme())));
            } else {
                if (checkLexeme("fn")) {
                    throw new ParserException(basicExpectComplexError("Access modifier [public/private]"));
                }
                throw new ParserException(basicExpectComplexError("Function declaration"));
            }
        }

        if (check(TokenType.IDENTIFIER)) {
            throw new ParserException(basicExpectComplexError("Function declaration"));
        }

        consumeCharSeq(TokenType.RIGHT_CP, "}");

        return functionDecls;
    }

    public Decl.FunctionDecl parseFunction(Decl.Scope scope) {
        Decl.Type functionType = null;
        String functionName;
        List<Decl.FunctionParam> paramList = new ArrayList<>();
        List<Stmt> stmtList;

        int line = peek().getLine();

        //Expect 'fn'
        if (!check(TokenType.KEYWORD)) throw new ParserException(basicExpectCharsError("fn"));
        consumeLexeme("fn", basicExpectCharsError("fn"));

        //Expect '<'
        consumeCharSeq(TokenType.LEFT_AP, "<");

        //Expect function type
        if (!check(TokenType.KEYWORD)) throw new ParserException(basicExpectComplexError("function type"));
        if (ParserStatics.functionTypes().contains(peek().getLexeme())) {
            functionType = Decl.Type.getTypeForLexeme(advance().getLexeme());
        }

        //Expect '>'
        consumeCharSeq(TokenType.RIGHT_AP, ">");

        //Expect function name
        functionName = consume(TokenType.IDENTIFIER, basicExpectComplexError("<function name>")).getLexeme();

        //Expect '('
        consumeCharSeq(TokenType.LEFT_P, ")");

        if (check(TokenType.RIGHT_P)) {
            //Expect ')'
            advance();
        } else if (check(TokenType.KEYWORD)) {
            //Expect paramList
            paramList = parseParamList();
        }

        //Expect '{'
        consumeCharSeq(TokenType.LEFT_CP, "{");

        //Expect body
        stmtList = parseStmtBlock();
        boolean returnStmt = false;
        for (Stmt stmt : stmtList) {
            if (stmt instanceof Stmt.ReturnStmt) {
                returnStmt = true;
                break;
            }
        }
        if (!returnStmt) stmtList.add(new Stmt.ReturnStmt(null, peek().getLine()));

        //Expect body end
        consumeCharSeq(TokenType.RIGHT_CP, "}");

        return new Decl.FunctionDecl(scope, functionType, functionName, paramList, stmtList, line);
    }

    public List<Decl.FunctionParam> parseParamList() {
        List<Decl.FunctionParam> paramList = new ArrayList<>();
        boolean paramListEnd = false;

        while (!paramListEnd) {
            Decl.Type paramType = null;
            String paramName;

            //Expect param Type
            if (check(TokenType.KEYWORD) && ParserStatics.varTypes().contains(peek().getLexeme())) {
                paramType = Decl.Type.getTypeForLexeme(advance().getLexeme());
            }

            //Expect param Name
            paramName = consume(TokenType.IDENTIFIER, basicExpectComplexError("<parameter name>")).getLexeme();

            paramList.add(new Decl.FunctionParam(paramType, paramName));

            //Check if should end with:
            //   Expect ')'
            paramListEnd = check(TokenType.RIGHT_P);

            //Expect ','
            if (!paramListEnd) {
                consumeCharSeq(TokenType.COMMA, ",");
            }
        }

        consumeCharSeq(TokenType.RIGHT_P, ")");

        return paramList;
    }

    public List<Stmt> parseStmtBlock() {
        List<Stmt> stmts = new ArrayList<>();

        while (!check(TokenType.RIGHT_CP)) {
            switch (peek().getTokenType()) {
                case KEYWORD -> {
                    if (ParserStatics.boolKeywords().contains(peek().getLexeme())) {
                        int line = peek().getLine();
                        stmts.add(new Stmt.ExprStmt(parseExpr(), line));
                        consumeSemiColon();
                        break;
                    }

                    if (ParserStatics.varTypes().contains(peek().getLexeme())) {
                        int line = peek().getLine();
                        stmts.add(new Stmt.VarDeclStmt(parseVarDecl(), line));
                        consumeSemiColon();
                    }

                    if (checkLexeme("return")) {
                        int line = advance().getLine();
                        if (check(TokenType.SEMI_COLON)) {
                            consumeSemiColon();
                            stmts.add(new Stmt.ReturnStmt(null, line));
                        } else {
                            Expr returnExpr = parseExpr();
                            consumeSemiColon();
                            stmts.add(new Stmt.ReturnStmt(returnExpr, line));
                        }
                    }
                }
                case OPERATOR_INC, OPERATOR_DEC, IDENTIFIER, NUM_LITERAL, CHAR_LITERAL -> {
                    int line = peek().getLine();
                    stmts.add(new Stmt.ExprStmt(parseExpr(), line));
                    consumeSemiColon();
                }
                default ->
                    throw new ParserException(complexShouldBeError(
                            "Expected statements in function body but found '" + peek().getLexeme() + "'."
                    ));

            }
        }

        return stmts;
    }

    public Decl.VariableDecl parseVarDecl() {
        Decl.Type varType;
        String varName;
        Expr initExpr;

        int line = peek().getLine();

        varType = Decl.Type.getTypeForLexeme(consume(TokenType.KEYWORD, basicExpectComplexError("var type")).getLexeme());
        varName = consume(TokenType.IDENTIFIER, basicExpectComplexError("<var name>")).getLexeme();

        consumeCharSeq(TokenType.ASSIGN_EQ, "=");
        initExpr = parseExpr();

        return new Decl.VariableDecl(varType, varName, initExpr, line);
    }

    public Expr parseExpr() {
        return parseAssignment();
    }

    public Expr parseAssignment() {
        Expr expr;

        if (ParserStatics.assignmentOperators().contains(peek2x().getTokenType())) {
            Expr.Variable var = new Expr.Variable(consume(
                    TokenType.IDENTIFIER, basicExpectComplexError("<var name>")).getLexeme(),
                    previous().getLine()
            );
            Expr.AssignmentOperator operator = Expr.AssignmentOperator.getOperatorForLexeme(advance().getLexeme());
            Expr right = parseAddSub();

            expr = new Expr.Assignment(var, operator, right, var.line());
        } else {
            expr = parseAddSub();
        }

        return expr;
    }

    public Expr parseAddSub() {
        Expr expr = parseMulDiv();

        while (match(
                TokenType.OPERATOR_ADD,
                TokenType.OPERATOR_SUB
        )) {
            Expr.BinaryOperator operator =
                    Expr.BinaryOperator.getOperatorForLexeme(
                            previous().getLexeme()
                    );

            Expr right = parseMulDiv();

            expr = new Expr.Binary(expr, operator, right, expr.line());
        }

        return expr;
    }

    public Expr parseMulDiv() {
        Expr expr = parsePowRt();

        while (match(
                TokenType.OPERATOR_MUL,
                TokenType.OPERATOR_DIV,
                TokenType.OPERATOR_MOD
        )) {
            Expr.BinaryOperator operator =
                    Expr.BinaryOperator.getOperatorForLexeme(
                            previous().getLexeme()
                    );

            Expr right = parsePowRt();

            expr = new Expr.Binary(expr, operator, right, expr.line());
        }

        return expr;
    }

    public Expr parsePowRt() {
        Expr expr = parseBrack();

        while (match(
                TokenType.OPERATOR_POW,
                TokenType.OPERATOR_RT
        )) {
            Expr.BinaryOperator operator = Expr.BinaryOperator.getOperatorForLexeme(previous().getLexeme());

            Expr right = parseBrack();

            expr = new Expr.Binary(expr, operator, right, expr.line());
        }

        return expr;
    }

    public Expr parseBrack() {
        if (!check(TokenType.LEFT_P)) return parseCast();

        consumeCharSeq(TokenType.LEFT_P, "(");

        Expr expr = parseExpr();

        consumeCharSeq(TokenType.RIGHT_P, ")");

        return expr;
    }

    public Expr parseCast() {
        Expr expr = parsePreFixUnary();

        while (match(TokenType.COLON_OPERATOR)) {
            if (!ParserStatics.varTypes().contains(peek().getLexeme())) {
                throw new ParserException(basicExpectComplexError("cast type"));
            }

            Decl.Type type = Decl.Type.getTypeForLexeme(advance().getLexeme());

            expr = new Expr.Cast(expr, type, expr.line());
        }

        return expr;
    }

    public Expr parsePreFixUnary() {
        Expr expr;

        if (ParserStatics.unaryOperators().contains(peek().getTokenType())) {
            Expr.UnaryOperator operator = Expr.UnaryOperator.getOperatorForLexeme(advance().getLexeme());

            Expr.Variable var = new Expr.Variable(consume(
                    TokenType.IDENTIFIER, basicExpectComplexError("<var name>")
            ).getLexeme(), previous().getLine());

            expr = new Expr.Unary(operator, var, false, var.line());
        } else {
            expr = parsePostFixUnary();
        }

        return expr;
    }

    public Expr parsePostFixUnary() {
        Expr expr;

        if (ParserStatics.unaryOperators().contains(peek2x().getTokenType())) {
            Expr.Variable var = new Expr.Variable(consume(
                    TokenType.IDENTIFIER, basicExpectComplexError("<var name>")
            ).getLexeme(), previous().getLine());
            Expr.UnaryOperator operator = Expr.UnaryOperator.getOperatorForLexeme(advance().getLexeme());

            expr = new Expr.Unary(operator, var, true, var.line());
        } else {
            expr = parseExprVal();
        }

        return expr;
    }

    public Expr parseExprVal() {
        if (isExprIntLiteral(peek())) {
            return new Expr.IntLiteral(Long.parseLong(
                    consume(TokenType.NUM_LITERAL, basicExpectComplexError("integer literal")).getLiteral()
            ), previous().getLine());
        } else if (isExprFloatLiteral(peek())) {
            return new Expr.FloatLiteral(Double.parseDouble(
                    consume(TokenType.NUM_LITERAL, basicExpectComplexError("floating point literal")).getLiteral()
            ), previous().getLine());
        } else if (isExprCharLiteral(peek())) {
            return new Expr.CharLiteral(
                    consume(TokenType.CHAR_LITERAL, basicExpectComplexError("char literal")).getLiteral().charAt(0),
                    previous().getLine()
            );
        } else if (isExprBoolLiteral(peek())) {
            return new Expr.BoolLiteral(Boolean.parseBoolean(
                    consume(TokenType.KEYWORD, basicExpectComplexError("bool literal [true/false]")).getLexeme()
            ), previous().getLine());
        } else if (isExprVar(peek(), peek2x())) {
            return new Expr.Variable(
                    consume(TokenType.IDENTIFIER, basicExpectComplexError("<var name>")).getLexeme(),
                    previous().getLine()
            );
        } else if (isExprMetCall(peek(), peek2x())) {
            return parseMetCall();
        } else throw new ParserException(basicExpectComplexError("<expression value>"));
    }

    public Expr.CallExpr parseMetCall() {
        String methodName = consume(TokenType.IDENTIFIER, basicExpectComplexError("<method name>")).getLexeme();
        int line = previous().getLine();

        consumeCharSeq(TokenType.LEFT_P, "(");
        List<Expr> params = new ArrayList<>();

        boolean isAtParamListEnd = check(TokenType.RIGHT_P);
        while (!isAtParamListEnd) {
            params.add(parseExpr());

            isAtParamListEnd = check(TokenType.RIGHT_P);

            if (!isAtParamListEnd) {
                consumeCharSeq(TokenType.COMMA, ",");
            }
        }

        consumeCharSeq(TokenType.RIGHT_P, ")");

        return new Expr.CallExpr(methodName, params, line);
    }

    public boolean isExprIntLiteral(@NonNull Token token) {
        return token.getTokenType() == TokenType.NUM_LITERAL
                && ParserStatics.isInteger(token.getLiteral())
                && !token.getLexeme().endsWith("f");
    }

    public boolean isExprFloatLiteral(@NonNull Token token) {
        return token.getTokenType() == TokenType.NUM_LITERAL
                && ParserStatics.isFloat(token.getLiteral())
                && token.getLexeme().endsWith("f");
    }

    public boolean isExprCharLiteral(@NonNull Token token) {
        return token.getTokenType() == TokenType.CHAR_LITERAL;
    }

    public boolean isExprBoolLiteral(@NonNull Token token) {
        return token.getTokenType() == TokenType.KEYWORD
                && ParserStatics.boolKeywords().contains(token.getLexeme());
    }

    public boolean isExprVar(@NonNull Token token, Token tokenB) {
        return token.getTokenType() == TokenType.IDENTIFIER
                && tokenB.getTokenType() != TokenType.LEFT_P;
    }

    public boolean isExprMetCall(@NonNull Token token, Token tokenB) {
        return token.getTokenType() == TokenType.IDENTIFIER
                && tokenB.getTokenType() == TokenType.LEFT_P;
    }

    public boolean isExprVal(Token token, Token tokenB) {
        return isExprIntLiteral(token) || isExprFloatLiteral(token)
                || isExprVar(token, tokenB) || isExprMetCall(token, tokenB)
                || isExprCharLiteral(token) || isExprBoolLiteral(token);
    }

    //privates
    private Token peek() {
        return tokens.get(current);
    }

    private Token peek2x() {
        if (tokens.size() > current + 1) {
            return tokens.get(current + 1);
        } else throw new ParserException(complexShouldBeError("File ended abruptly."));
    }

    private Token advance() {
        if (!isAtEnd()) {
            current++;
        }

        return tokens.get(current - 1);
    }

    private boolean check(TokenType type) {
        return peek().getTokenType() == type;
    }
    private boolean checkLexeme(String lexeme) {
        return peek().getLexeme().equals(lexeme);
    }

    private boolean match(TokenType @NonNull ... types) {
        for (TokenType type : types) {
            if (check(type)) {
                advance();
                return true;
            }
        }

        return false;
    }
    private boolean matchLexeme(String @NonNull ... lexemes) {
        for (String lexeme : lexemes) {
            if (checkLexeme(lexeme)) {
                advance();
                return true;
            }
        }

        return false;
    }

    private Token consume(TokenType type, String message) {
        if (check(type)) {
            return advance();
        }

        throw new ParserException(message);
    }
    private Token consumeLexeme(String lexeme, String message) {
        if (checkLexeme(lexeme)) {
            return advance();
        }

        throw new ParserException(message);
    }

    private Token previous() {
        return tokens.get(current - 1);
    }

    private boolean isAtEnd() {
        return peek().getTokenType() == TokenType.END;
    }

    private Token consumeSemiColon() {
        return consumeCharSeq(TokenType.SEMI_COLON, ";");
    }

    private Token consumeCharSeq(TokenType tokenType, String charSeq) {
        return consume(tokenType, basicExpectCharsError(charSeq));
    }

    //Error builders
    private @NonNull String basicExpectCharsError(String expected) {
        return basicExpectComplexError(String.format("'%s'", expected));
    }

    private @NonNull String basicExpectComplexError(String expected) {
        if (current > 0) {
            return String.format("Expected %s after '%s' at line %d, but found '%s'",
                    expected, previous().getLexeme(), peek().getLine(), peek().getLexeme());
        } else {
            return String.format("Expected %s at line %d, but found '%s'",
                    expected, peek().getLine(), peek().getLexeme());
        }
    }

    private @NonNull String complexShouldBeError(String msg) {
        return msg + " (line " + peek().getLine() + ")";
    }
}
