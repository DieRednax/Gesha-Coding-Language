package com.redfox.gesha.ast;

import java.util.List;
import java.util.Objects;

/**
 * Produces a readable, tree-shaped representation of a Gesha AST.
 *
 * Usage:
 *     System.out.println(AstPrinter.print(program));
 */
public final class AstPrinter {
    private AstPrinter() {}

    public static String print(Program program) {
        Objects.requireNonNull(program, "program");
        AstPrinter printer = new AstPrinter();
        printer.line("Program");
        printer.printClassDecl(program.classDecl(), true);
        return printer.output.toString();
    }

    public static String print(Decl decl) {
        AstPrinter printer = new AstPrinter();
        printer.printDecl(decl, "", true);
        return printer.output.toString();
    }

    public static String print(Stmt stmt) {
        AstPrinter printer = new AstPrinter();
        printer.printStmt(stmt, "", true);
        return printer.output.toString();
    }

    public static String print(Expr expr) {
        AstPrinter printer = new AstPrinter();
        printer.printExpr(expr, "", true);
        return printer.output.toString();
    }

    private final StringBuilder output = new StringBuilder();

    private void line(String text) {
        output.append(text).append(System.lineSeparator());
    }

    private void child(String prefix, boolean last, String label) {
        line(prefix + (last ? "└── " : "├── ") + label);
    }

    private String nextPrefix(String prefix, boolean last) {
        return prefix + (last ? "    " : "│   ");
    }

    private void printClassDecl(Decl.ClassDecl decl, boolean rootChild) {
        if (decl == null) {
            line(rootChild ? "└── <null class declaration>" : "<null class declaration>");
            return;
        }

        line("└── " + decl.classType() + " " + decl.name());
        List<Decl.FunctionDecl> functions = decl.decls();
        if (functions == null || functions.isEmpty()) {
            line("    └── <no declarations>");
            return;
        }

        for (int i = 0; i < functions.size(); i++) {
            boolean last = i == functions.size() - 1;
            printFunction(functions.get(i), "    ", last);
        }
    }

    private void printDecl(Decl decl, String prefix, boolean last) {
        if (decl == null) {
            child(prefix, last, "<null declaration>");
            return;
        }

        if (decl instanceof Decl.ClassDecl classDecl) {
            child(prefix, last, classDecl.classType() + " " + classDecl.name());
            String nestedPrefix = nextPrefix(prefix, last);
            List<Decl.FunctionDecl> functions = classDecl.decls();
            if (functions == null || functions.isEmpty()) {
                child(nestedPrefix, true, "<no declarations>");
            } else {
                for (int i = 0; i < functions.size(); i++) {
                    printFunction(functions.get(i), nestedPrefix, i == functions.size() - 1);
                }
            }
        } else if (decl instanceof Decl.FunctionDecl functionDecl) {
            printFunction(functionDecl, prefix, last);
        } else if (decl instanceof Decl.VariableDecl variableDecl) {
            child(prefix, last, "VariableDecl: " + variableDecl.type() + " " + variableDecl.name());
            if (variableDecl.init() != null) {
                printExpr(variableDecl.init(), nextPrefix(prefix, last), true);
            }
        } else {
            child(prefix, last, "<unknown declaration: " + decl.getClass().getSimpleName() + ">");
        }
    }

    private void printFunction(Decl.FunctionDecl function, String prefix, boolean last) {
        if (function == null) {
            child(prefix, last, "<null function declaration>");
            return;
        }

        String signature = "FunctionDecl: " + function.scope() + " "
                + function.type() + " " + function.name();
        child(prefix, last, signature);
        String nestedPrefix = nextPrefix(prefix, last);

        List<Decl.FunctionParam> params = function.params();
        if (params == null || params.isEmpty()) {
            child(nestedPrefix, false, "Parameters");
            child(nestedPrefix + "│   ", true, "<none>");
        } else {
            child(nestedPrefix, false, "Parameters");
            String paramsPrefix = nestedPrefix + "│   ";
            for (int i = 0; i < params.size(); i++) {
                Decl.FunctionParam param = params.get(i);
                child(paramsPrefix, i == params.size() - 1,
                        param == null ? "<null parameter>" : param.type() + " " + param.name());
            }
        }

        child(nestedPrefix, true, "Body");
        String bodyPrefix = nestedPrefix + "    ";
        List<Stmt> statements = function.stmts();
        if (statements == null || statements.isEmpty()) {
            child(bodyPrefix, true, "<empty>");
        } else {
            for (int i = 0; i < statements.size(); i++) {
                printStmt(statements.get(i), bodyPrefix, i == statements.size() - 1);
            }
        }
    }

    private void printStmt(Stmt stmt, String prefix, boolean last) {
        if (stmt == null) {
            child(prefix, last, "<null statement>");
            return;
        }

        if (stmt instanceof Stmt.VarDeclStmt varDeclStmt) {
            Decl.VariableDecl decl = varDeclStmt.decl();
            child(prefix, last, "VarDeclStmt");
            String nestedPrefix = nextPrefix(prefix, last);
            if (decl == null) {
                child(nestedPrefix, true, "<null variable declaration>");
            } else {
                child(nestedPrefix, decl.init() == null, "VariableDecl: " + decl.type() + " " + decl.name());
                if (decl.init() != null) {
                    printExpr(decl.init(), nextPrefix(nestedPrefix, decl.init() == null), true);
                }
            }
        } else if (stmt instanceof Stmt.ExprStmt exprStmt) {
            child(prefix, last, "ExprStmt");
            printExpr(exprStmt.expr(), nextPrefix(prefix, last), true);
        } else if (stmt instanceof Stmt.ReturnStmt returnStmt) {
            child(prefix, last, "ReturnStmt");
            if (returnStmt.expr() == null) {
                child(nextPrefix(prefix, last), true, "<void>");
            } else {
                printExpr(returnStmt.expr(), nextPrefix(prefix, last), true);
            }
        } else {
            child(prefix, last, "<unknown statement: " + stmt.getClass().getSimpleName() + ">");
        }
    }

    private void printExpr(Expr expr, String prefix, boolean last) {
        if (expr == null) {
            child(prefix, last, "<null expression>");
            return;
        }

        if (expr instanceof Expr.IntLiteral literal) {
            child(prefix, last, "IntLiteral: " + literal.value());
        } else if (expr instanceof Expr.LongLiteral literal) {
            child(prefix, last, "LongLiteral: " + literal.value());
        } else if (expr instanceof Expr.FloatLiteral literal) {
            child(prefix, last, "FloatLiteral: " + literal.value());
        } else if (expr instanceof Expr.DoubleLiteral literal) {
            child(prefix, last, "DoubleLiteral: " + literal.value());
        } else if (expr instanceof Expr.Variable variable) {
            child(prefix, last, "Variable: " + variable.name());
        } else if (expr instanceof Expr.CallExpr call) {
            child(prefix, last, "CallExpr: " + call.name());
            String argsPrefix = nextPrefix(prefix, last);
            List<Expr> args = call.inputParams();
            if (args == null || args.isEmpty()) {
                child(argsPrefix, true, "Arguments: <none>");
            } else {
                child(argsPrefix, true, "Arguments");
                String argPrefix = argsPrefix + "    ";
                for (int i = 0; i < args.size(); i++) {
                    printExpr(args.get(i), argPrefix, i == args.size() - 1);
                }
            }
        } else if (expr instanceof Expr.Binary binary) {
            child(prefix, last, "Binary: " + binary.operator() + " (" + operatorLexeme(binary.operator()) + ")");
            String nestedPrefix = nextPrefix(prefix, last);
            printExpr(binary.expr1(), nestedPrefix, false);
            printExpr(binary.expr2(), nestedPrefix, true);
        } else {
            child(prefix, last, "<unknown expression: " + expr.getClass().getSimpleName() + ">");
        }
    }

    private String operatorLexeme(Expr.BinaryOperator operator) {
        if (operator == null) return "?";
        return switch (operator) {
            case ADD -> "+";
            case SUB -> "-";
            case MUL -> "*";
            case DIV -> "/";
            case POW -> "^";
            case RT -> "\\";
            case MOD -> "%";
        };
    }
}
