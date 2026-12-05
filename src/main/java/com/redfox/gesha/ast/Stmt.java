package com.redfox.gesha.ast;

public sealed interface Stmt permits
        Stmt.VarDeclStmt, Stmt.ExprStmt, Stmt.ReturnStmt {

    record VarDeclStmt(Decl.VariableDecl decl) implements Stmt {}
    record ExprStmt(Expr expr) implements Stmt {}
    record ReturnStmt(Expr expr) implements Stmt {}
}
