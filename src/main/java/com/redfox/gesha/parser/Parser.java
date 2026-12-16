package com.redfox.gesha.parser;

import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;
import com.redfox.gesha.ast.Program;
import com.redfox.gesha.ast.Stmt;
import com.redfox.gesha.parser.statics.ParserStatics;
import com.redfox.gesha.tokenizer.Token;
import com.redfox.gesha.tokenizer.TokenType;
import lombok.Getter;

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
        return new Program(parseClass());
    }

    public Decl.ClassDecl parseClass() {
        Decl.ClassType classType = null;
        String className;
        List<Decl.FunctionDecl> functionDecls;
        if (check(TokenType.KEYWORD)) {
            if (ParserStatics.classDeclKeywords().contains(peek().getLexeme())) {
                classType = Decl.ClassType.getClassTypeForLexeme(advance().getLexeme());
            }
        }

        if (classType == null) throw new ParserException(basicExpectComplexError("[module]"));

        className = consume(TokenType.IDENTIFIER, basicExpectComplexError("[class name]")).getLexeme();
        functionDecls = parseClassBlock();

        return new Decl.ClassDecl(classType, className, functionDecls);
    }

    public List<Decl.FunctionDecl> parseClassBlock() {
        List<Decl.FunctionDecl> functionDecls = new ArrayList<>();
        consume(TokenType.LEFT_CP, basicExpectCharsError("{"));

        while (check(TokenType.KEYWORD)) {
            if (ParserStatics.functionAccScopeKeywords().contains(peek().getLexeme())) {
                functionDecls.add(parseFunction(Decl.Scope.getScopeForLexeme(advance().getLexeme())));
            }
        }

        consume(TokenType.RIGHT_CP, basicExpectCharsError("}"));

        return functionDecls;
    }

    public Decl.FunctionDecl parseFunction(Decl.Scope scope) {
        Decl.Type functionType = null;
        String functionName;
        List<Decl.FunctionParam> paramList = new ArrayList<>();
        List<Stmt> stmtList;

        //Expect 'fn'
        if (!check(TokenType.KEYWORD)) throw new ParserException(basicExpectCharsError("fn"));
        consumeLexeme("fn", basicExpectCharsError("fn"));

        //Expect '<'
        consume(TokenType.LEFT_AP, basicExpectCharsError("<"));

        //Expect function type
        if (!check(TokenType.KEYWORD)) throw new ParserException(basicExpectComplexError("function type"));
        if (ParserStatics.functionTypes().contains(peek().getLexeme())) {
            functionType = Decl.Type.getTypeForLexeme(advance().getLexeme());
        }

        //Expect '>'
        consume(TokenType.RIGHT_AP, basicExpectCharsError("'>'"));

        //Expect function name
        functionName = consume(TokenType.IDENTIFIER, basicExpectComplexError("[function name]")).getLexeme();

        //Expect '('
        consume(TokenType.LEFT_P, basicExpectCharsError("("));

        if (check(TokenType.RIGHT_P)) {
            //Expect ')'
            advance();
        } else if (check(TokenType.KEYWORD)) {
            //Expect paramList
            paramList = parseParamList();
        }

        //Expect '{'
        consume(TokenType.LEFT_CP, basicExpectCharsError("{"));

        //Expect body
        stmtList = parseStmtBlock();
        boolean returnStmt = false;
        for (Stmt stmt : stmtList) {
            if (stmt instanceof Stmt.ReturnStmt) {
                returnStmt = true;
                break;
            }
        }
        if (!returnStmt) stmtList.add(new Stmt.ReturnStmt(null));

        //Expect body end
        consume(TokenType.RIGHT_CP, basicExpectCharsError("}"));

        return new Decl.FunctionDecl(scope, functionType, functionName, paramList, stmtList);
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
            paramName = consume(TokenType.IDENTIFIER, basicExpectComplexError("[parameter name]")).getLexeme();

            paramList.add(new Decl.FunctionParam(paramType, paramName));

            //Check if should end with:
            //   Expect ')'
            paramListEnd = check(TokenType.RIGHT_P);
        }

        return paramList;
    }

    public List<Stmt> parseStmtBlock() {
        List<Stmt> stmts = new ArrayList<>();

        while (!check(TokenType.RIGHT_CP)) {
            switch (peek().getTokenType()) {
                case KEYWORD -> {
                    if (ParserStatics.varTypes().contains(peek().getLexeme())) {
                        stmts.add(new Stmt.VarDeclStmt(parseVarDecl()));
                    }

                    if (checkLexeme("return")) {
                        advance();
                        if (check(TokenType.SEMI_COLON)) {
                            advance();
                            stmts.add(new Stmt.ReturnStmt(null));
                        } else {
                            Expr returnExpr = parseExpr();
                            consume(TokenType.SEMI_COLON, "Expected ';'");
                            stmts.add(new Stmt.ReturnStmt(returnExpr));
                        }
                    }
                }
                case IDENTIFIER -> {

                }
            }
        }

        return stmts;
    }

    public Decl.VariableDecl parseVarDecl() {
        Decl.Type varType;
        String varName;
        Expr initExpr;

        varType = Decl.Type.getTypeForLexeme(consume(TokenType.KEYWORD, "Expected var type").getLexeme());
        varName = consume(TokenType.IDENTIFIER, "Expected variable name at line " + peek().getLine() + ", but found" + peek()).getLexeme();

        consume(TokenType.ASSIGN_EQ, "Expected '='");
        initExpr = parseExpr();

        consume(TokenType.SEMI_COLON, "Expected ';'");

        return new Decl.VariableDecl(varType, varName, initExpr);
    }

//    public Expr parseExpr() {
//        switch (peek().getTokenType()) {
//            case NUM_LITERAL -> {
//                Expr returnExpr;
//                returnExpr = parseExprVal();
//
//                switch (peek().getTokenType()) {
//                    case OPERATOR_ADD, OPERATOR_SUB ->
//                        returnExpr = parseAddSub(returnExpr);
//                    case OPERATOR_MUL, OPERATOR_DIV, OPERATOR_MOD ->
//                        returnExpr = parseMulDiv(returnExpr);
//
//                }
//
//                consume(TokenType.SEMI_COLON, "Expected ';', but found: " + peek());
//                return returnExpr;
//            }
//            case IDENTIFIER -> {
//                Expr returnExpr;
//                returnExpr = parseExprVal();
//
//                switch (peek().getTokenType()) {
//                    case OPERATOR_ADD, OPERATOR_SUB ->
//                            returnExpr = parseAddSub(returnExpr);
//                    case OPERATOR_MUL, OPERATOR_DIV, OPERATOR_MOD ->
//                            returnExpr = parseMulDiv(returnExpr);
//
//                }
//
//                consume(TokenType.SEMI_COLON, "Expected ';'");
//                return returnExpr;
//            }
//            default -> {
//                return null;
//            }
//        }
//    }

    public Expr parseExpr() {
        return parseAddSub();
    }

//    public Expr.Binary parseAddSub(Expr operand1) {
//        Expr.BinaryOperator operator = Expr.BinaryOperator.getOperatorForLexeme(advance().getLexeme());
//        Expr operand2 = null;
//
//        switch (peek2x().getTokenType()) {
//            case SEMI_COLON -> operand2 = parseExprVal();
//            case OPERATOR_ADD, OPERATOR_SUB -> {
//                operand2 = parseExprVal();
//                return parseAddSub(new Expr.Binary(operand1, operator, operand2));
//            }
//            case OPERATOR_MUL, OPERATOR_DIV, OPERATOR_MOD ->
//                operand2 = parseMulDiv(parseExprVal());
//
//        }
//
//        return new Expr.Binary(operand1, operator, operand2);
//    }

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

            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

//    public Expr.Binary parseMulDiv(Expr operand1) {
//        Expr.BinaryOperator operator = Expr.BinaryOperator.getOperatorForLexeme(advance().getLexeme());
//        Expr operand2 = null;
//
//        switch (peek2x().getTokenType()) {
//            case SEMI_COLON -> operand2 = parseExprVal();
//            case OPERATOR_MUL, OPERATOR_DIV, OPERATOR_MOD -> {
//                operand2 = parseExprVal();
//                return parseMulDiv(new Expr.Binary(operand1, operator, operand2));
//            }
//            case OPERATOR_ADD, OPERATOR_SUB -> {
//                operand2 = parseExprVal();
//                return parseAddSub(new Expr.Binary(operand1, operator, operand2));
//            }
//        }
//
//        return new Expr.Binary(operand1, operator, operand2);
//    }

    public Expr parseMulDiv() {
        Expr expr = parseExprVal();

        while (match(
                TokenType.OPERATOR_MUL,
                TokenType.OPERATOR_DIV,
                TokenType.OPERATOR_MOD
        )) {
            Expr.BinaryOperator operator =
                    Expr.BinaryOperator.getOperatorForLexeme(
                            previous().getLexeme()
                    );

            Expr right = parseExprVal();

            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    public Expr parseExprVal() {
        if (isExprIntLiteral(peek())) {
            return new Expr.IntLiteral(Long.parseLong(
                    consume(TokenType.NUM_LITERAL, "Expected int literal").getLiteral()
            ));
        } else if (isExprFloatLiteral(peek())) {
            return new Expr.FloatLiteral(Double.parseDouble(
                    consume(TokenType.NUM_LITERAL, "Expected float literal").getLiteral()
            ));
        } else if (isExprVar(peek(), peek2x())) {
            return new Expr.Variable(
                    consume(TokenType.IDENTIFIER, "Expected variable name").getLexeme()
            );
        } else throw new ParserException("Expected expression value");
    }

    public boolean isExprIntLiteral(Token token) {
        return token.getTokenType() == TokenType.NUM_LITERAL
                && ParserStatics.isInteger(token.getLiteral());
    }

    public boolean isExprFloatLiteral(Token token) {
        return token.getTokenType() == TokenType.NUM_LITERAL
                && ParserStatics.isFloat(token.getLiteral());
    }

    public boolean isExprVar(Token token, Token tokenB) {
        return token.getTokenType() == TokenType.IDENTIFIER
                && tokenB.getTokenType() != TokenType.LEFT_P;
    }

    public boolean isExprVal(Token token, Token tokenB) {
        return isExprIntLiteral(token) || isExprFloatLiteral(token) || isExprVar(token, tokenB);
    }

    //privates
    private Token peek() {
        return tokens.get(current);
    }

    private Token peek2x() {
        return tokens.get(current + 1);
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

    private boolean match(TokenType... types) {
        for (TokenType type : types) {
            if (check(type)) {
                advance();
                return true;
            }
        }

        return false;
    }
    private boolean matchLexeme(String... lexemes) {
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


    //Error builders
    private String basicExpectCharsError(String expected) {
        return basicExpectComplexError(String.format("'%s'", expected));
    }

    private String basicExpectComplexError(String expected) {
        return String.format("Expected %s at line %d, but found '%s'", expected, peek().getLine(), peek().getLexeme());
    }
}
