package com.redfox.gesha.ast;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Prints a Gesha AST as a readable tree. */
public final class AstPrinter {
    private AstPrinter() {}

    public static String print(Program program) {
        Objects.requireNonNull(program, "program");
        return render(new Node("Program", List.of(declNode(program.classDecl()))));
    }

    public static String print(Decl decl) {
        return render(declNode(decl));
    }

    public static String print(Stmt stmt) {
        return render(stmtNode(stmt));
    }

    public static String print(Expr expr) {
        return render(exprNode(expr));
    }

    private static Node declNode(Decl decl) {
        if (decl == null) return node("<null declaration>");

        if (decl instanceof Decl.ClassDecl d) {
            List<Node> children = new ArrayList<>();
            for (Decl.FunctionDecl function : d.decls()) children.add(declNode(function));
            if (children.isEmpty()) children.add(node("<no declarations>"));
            return new Node(d.classType() + " " + d.name(), children);
        }

        if (decl instanceof Decl.FunctionDecl d) {
            List<Node> children = new ArrayList<>();
            List<Node> params = new ArrayList<>();
            for (Decl.FunctionParam p : d.params()) {
                params.add(node(p.type() + " " + p.name()));
            }
            if (params.isEmpty()) params.add(node("<none>"));
            children.add(new Node("Parameters", params));

            List<Node> statements = new ArrayList<>();
            for (Stmt stmt : d.stmts()) statements.add(stmtNode(stmt));
            if (statements.isEmpty()) statements.add(node("<empty>"));
            children.add(new Node("Body", statements));
            return new Node("FunctionDecl: " + d.scope() + " " + d.type() + " " + d.name(), children);
        }

        if (decl instanceof Decl.VariableDecl d) {
            List<Node> children = new ArrayList<>();
            children.add(d.init() == null ? node("Initializer: <none>") :
                    new Node("Initializer", List.of(exprNode(d.init()))));
            return new Node("VariableDecl: " + d.type() + " " + d.name(), children);
        }

        return node("<unknown declaration: " + decl.getClass().getSimpleName() + ">");
    }

    private static Node stmtNode(Stmt stmt) {
        if (stmt == null) return node("<null statement>");
        if (stmt instanceof Stmt.VarDeclStmt s) return new Node("VarDeclStmt", List.of(declNode(s.decl())));
        if (stmt instanceof Stmt.ExprStmt s) return new Node("ExprStmt", List.of(exprNode(s.expr())));
        if (stmt instanceof Stmt.ReturnStmt s) {
            return new Node("ReturnStmt", List.of(s.expr() == null ? node("<void>") : exprNode(s.expr())));
        }
        return node("<unknown statement: " + stmt.getClass().getSimpleName() + ">");
    }

    private static Node exprNode(Expr expr) {
        if (expr == null) return node("<null expression>");
        if (expr instanceof Expr.IntLiteral e) return node("IntLiteral: " + e.value());
        if (expr instanceof Expr.FloatLiteral e) return node("FloatLiteral: " + e.value());
        if (expr instanceof Expr.CharLiteral e) return node("CharLiteral: '" + e.value() + "' (" + (int)e.value() + ")");
        if (expr instanceof Expr.BoolLiteral e) return node("BoolLiteral: " + e.value());
        if (expr instanceof Expr.Variable e) return node("Variable: " + e.name());

        if (expr instanceof Expr.Cast e) {
            return new Node("Cast: " + e.type(),
                    List.of(exprNode(e.cast())));
        }

        if (expr instanceof Expr.CallExpr e) {
            List<Node> args = new ArrayList<>();
            for (Expr arg : e.inputParams()) args.add(exprNode(arg));
            if (args.isEmpty()) args.add(node("<none>"));
            return new Node("CallExpr: " + e.name(), List.of(new Node("Arguments", args)));
        }

        if (expr instanceof Expr.Unary e) {
            String position = e.postfix() ? "postfix" : "prefix";
            return new Node("Unary: " + unaryLexeme(e.operator()) + " (" + position + ")",
                    List.of(exprNode(e.expr())));
        }

        if (expr instanceof Expr.Binary e) {
            return new Node("Binary: " + e.operator() + " (" + binaryLexeme(e.operator()) + ")",
                    List.of(exprNode(e.expr1()), exprNode(e.expr2())));
        }

        if (expr instanceof Expr.Assignment e) {
            return new Node("Assignment: " + e.operator() + " (" + assignmentLexeme(e.operator()) + ")",
                    List.of(new Node("Target", List.of(exprNode(e.target()))),
                            new Node("Value", List.of(exprNode(e.val())))));
        }

        return node("<unknown expression: " + expr.getClass().getSimpleName() + ">");
    }

    private static String binaryLexeme(Expr.BinaryOperator operator) {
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

    private static String unaryLexeme(Expr.UnaryOperator operator) {
        if (operator == null) return "?";
        return switch (operator) {
            case INCR -> "++";
            case DECR -> "--";
        };
    }

    private static String assignmentLexeme(Expr.AssignmentOperator operator) {
        if (operator == null) return "?";
        return switch (operator) {
            case ASSIGN -> "=";
            case ADD_ASS -> "+=";
            case SUB_ASS -> "-=";
            case MUL_ASS -> "*=";
            case DIV_ASS -> "/=";
        };
    }

    private static Node node(String label) {
        return new Node(label, List.of());
    }

    private static String render(Node root) {
        StringBuilder out = new StringBuilder();
        out.append(root.label()).append(System.lineSeparator());
        for (int i = 0; i < root.children().size(); i++) {
            renderChild(root.children().get(i), "", i == root.children().size() - 1, out);
        }
        return out.toString();
    }

    private static void renderChild(Node node, String prefix, boolean last, StringBuilder out) {
        out.append(prefix).append(last ? "└── " : "├── ").append(node.label())
                .append(System.lineSeparator());
        String childPrefix = prefix + (last ? "    " : "│   ");
        for (int i = 0; i < node.children().size(); i++) {
            renderChild(node.children().get(i), childPrefix,
                    i == node.children().size() - 1, out);
        }
    }

    private record Node(String label, List<Node> children) {
        private Node {
            children = List.copyOf(children);
        }
    }
}
