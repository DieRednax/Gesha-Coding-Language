package com.redfox.gesha.ast;

public sealed interface Stmt permits
        Stmt.VarDeclStmt, Stmt.ExprStmt, Stmt.ReturnStmt {

    int line();

    record VarDeclStmt(Decl.VariableDecl decl, int line) implements Stmt {}
    record ExprStmt(Expr expr, int line) implements Stmt {}
    record ReturnStmt(Expr expr, int line) implements Stmt {}
}
