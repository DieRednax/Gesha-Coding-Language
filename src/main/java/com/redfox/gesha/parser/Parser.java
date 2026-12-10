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

        if (classType == null) throw new ParserException("Expected [module], but found: " + peek());

        className = consume(TokenType.IDENTIFIER, "Expected className after keyword").getLexeme();
        functionDecls = parseClassBlock();

        return new Decl.ClassDecl(classType, className, functionDecls);
    }

    public List<Decl.FunctionDecl> parseClassBlock() {
        List<Decl.FunctionDecl> functionDecls = new ArrayList<>();
        consume(TokenType.LEFT_CP, "Expected '{'");

        while (check(TokenType.KEYWORD)) {
            if (ParserStatics.functionAccScopeKeywords().contains(peek().getLexeme())) {
                functionDecls.add(parseFunction(Decl.Scope.getScopeForLexeme(advance().getLexeme())));
            }
        }

        consume(TokenType.RIGHT_CP, "Expected '}'");

        return functionDecls;
    }

    public Decl.FunctionDecl parseFunction(Decl.Scope scope) {
        Decl.Type functionType = null;
        String functionName;
        List<Decl.FunctionParam> paramList = new ArrayList<>();
        List<Stmt> stmtList;

        //Expect 'f'
        if (!check(TokenType.KEYWORD)) throw new ParserException("Expected function decleration 'f'");
        consumeLexeme("f", "Expected function decleration 'f'");

        //Expect '<'
        consume(TokenType.LEFT_AP, "Expected opening '<'");

        //Expect function type
        if (!check(TokenType.KEYWORD)) throw new ParserException("Expected function type");
        if (ParserStatics.functionTypes().contains(peek().getLexeme())) {
            functionType = Decl.Type.getTypeForLexeme(advance().getLexeme());
        }

        //Expect '>'
        consume(TokenType.RIGHT_AP, "Expected closing '>'");

        //Expect function name
        functionName = consume(TokenType.IDENTIFIER, "Expected function name").getLexeme();

        //Expect '('
        consume(TokenType.LEFT_P, "Expected '('");

        if (check(TokenType.RIGHT_P)) {
            //Expect ')'
            advance();
        } else if (check(TokenType.KEYWORD)) {
            //Expect paramList
            paramList = parseParamList();
        }

        //Expect '{'
        consume(TokenType.LEFT_CP, "Expected '{'");

        //Expect body
        stmtList = parseFunctionBlock();
        boolean returnStmt = false;
        for (Stmt stmt : stmtList) {
            if (stmt instanceof Stmt.ReturnStmt) {
                returnStmt = true;
                break;
            }
        }
        if (!returnStmt) stmtList.add(new Stmt.ReturnStmt(null));

        //Expect body end
        consume(TokenType.RIGHT_CP, "Expected '}'");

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
            paramName = consume(TokenType.IDENTIFIER, "Expected parameter name").getLexeme();

            paramList.add(new Decl.FunctionParam(paramType, paramName));

            //Check if should end with:
            //   Expect ')'
            paramListEnd = check(TokenType.RIGHT_P);
        }

        return paramList;
    }

    public List<Stmt> parseFunctionBlock() {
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
        varName = consume(TokenType.IDENTIFIER, "Expected variable name").getLexeme();

        consume(TokenType.ASSIGN_EQ, "Expected '='");
        initExpr = parseExpr();

        return new Decl.VariableDecl(varType, varName, initExpr);
    }

    public Expr parseExpr() {
        switch (peek().getTokenType()) {
            case NUM_LITERAL -> {
                Expr returnExpr = null;
                if (ParserStatics.isInteger(peek().getLiteral())) {
                    returnExpr = new Expr.IntLiteral(Long.parseLong(
                            consume(TokenType.NUM_LITERAL, "Expected number literal").getLiteral())
                    );
                } else if (ParserStatics.isFloat(peek().getLiteral())) {
                    returnExpr = new Expr.FloatLiteral(Double.parseDouble(
                            consume(TokenType.NUM_LITERAL, "Expected number literal").getLiteral())
                    );
                }
                consume(TokenType.SEMI_COLON, "Expected ';', but found: " + peek());
                return returnExpr;
            }
            case IDENTIFIER -> {
                Expr returnExpr = null;

                switch (peek2x().getTokenType()) {
                    case SEMI_COLON ->
                        returnExpr = new Expr.Variable(
                                consume(TokenType.IDENTIFIER, "Expected variable name"
                                ).getLexeme());

                }

                consume(TokenType.SEMI_COLON, "Expected ';'");
                return returnExpr;
            }
            default -> {
                return null;
            }
        }
    }

    //privates
    private Token peek() {
        return tokens.get(current);
    }

    private Token peek2x() {
        return tokens.get(current + 2);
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

    private boolean isAtEnd() {
        return peek().getTokenType() == TokenType.END;
    }
}
