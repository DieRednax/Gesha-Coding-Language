package com.redfox.gesha.ast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public sealed interface Expr permits
        Expr.IntLiteral, Expr.FloatLiteral, Expr.LongLiteral, Expr.DoubleLiteral,
        Expr.CharLiteral, Expr.BoolLiteral,
        Expr.Variable, Expr.Cast, Expr.Unary, Expr.Binary, Expr.CallExpr, Expr.Assignment {

    int line();

    record IntLiteral(long value, int line) implements Expr {}
    record FloatLiteral(double value, int line) implements Expr {}
    record LongLiteral(long value, int line) implements Expr {}
    record DoubleLiteral(double value, int line) implements Expr {}

    record CharLiteral(char value, int line) implements Expr {}
    record BoolLiteral(boolean value, int line) implements Expr {}

    record Variable(String name, int line) implements Expr {}

    record CallExpr(String name, List<Expr> inputParams, int line) implements Expr {
        public CallExpr {
            inputParams = List.copyOf(inputParams);
        }
    }

    record Cast(Expr cast, Decl.Type type, int line) implements Expr {}

    record Unary(UnaryOperator operator, Expr.Variable expr, boolean postfix, int line) implements Expr {}

    record Binary(
            Expr expr1,
            BinaryOperator operator,
            Expr expr2,
            int line
    ) implements Expr {}

    record Assignment(Expr.Variable target, AssignmentOperator operator, Expr val, int line) implements Expr {}

    enum BinaryOperator {
        ADD("+"),
        SUB("-"),
        MUL("*"),
        DIV("/"),
        POW("^"),
        RT("\\"),
        MOD("%");

        private String lexeme;
        private static Map<String, BinaryOperator> LEXEME_MAP = new HashMap<>();

        static {
            for (BinaryOperator op : values()) {
                LEXEME_MAP.put(op.lexeme, op);
            }
        }

        BinaryOperator(String lexeme) {
            this.lexeme = lexeme;
        }

        public static BinaryOperator getOperatorForLexeme(String lexeme) {
            BinaryOperator binaryOperator = LEXEME_MAP.get(lexeme);
            if (binaryOperator == null) {
                throw new IllegalArgumentException("Unkown operator lexeme: " + lexeme);
            }
            return binaryOperator;
        }

        public String getLexeme() {
            return lexeme;
        }

        @Override
        public String toString() {
            return lexeme;
        }
    }

    enum UnaryOperator {
        INCR("++"),
        DECR("--");

        private String lexeme;
        private static Map<String, UnaryOperator> LEXEME_MAP = new HashMap<>();

        static {
            for (UnaryOperator op : values()) {
                LEXEME_MAP.put(op.lexeme, op);
            }
        }

        UnaryOperator(String lexeme) {
            this.lexeme = lexeme;
        }

        public static UnaryOperator getOperatorForLexeme(String lexeme) {
            UnaryOperator operator = LEXEME_MAP.get(lexeme);
            if (operator == null) {
                throw new IllegalArgumentException("Unkown operator lexeme: " + lexeme);
            }
            return operator;
        }

        public String getLexeme() {
            return lexeme;
        }

        @Override
        public String toString() {
            return lexeme;
        }
    }

    enum AssignmentOperator {
        ASSIGN("="),
        ADD_ASS("+="),
        SUB_ASS("-="),
        MUL_ASS("*="),
        DIV_ASS("/=");

        private String lexeme;
        private static Map<String, AssignmentOperator> LEXEME_MAP = new HashMap<>();

        static {
            for (AssignmentOperator op : values()) {
                LEXEME_MAP.put(op.lexeme, op);
            }
        }

        AssignmentOperator(String lexeme) {
            this.lexeme = lexeme;
        }

        public static AssignmentOperator getOperatorForLexeme(String lexeme) {
            AssignmentOperator operator = LEXEME_MAP.get(lexeme);
            if (operator == null) {
                throw new IllegalArgumentException("Unkown operator lexeme: " + lexeme);
            }
            return operator;
        }

        public String getLexeme() {
            return lexeme;
        }

        @Override
        public String toString() {
            return lexeme;
        }
    }
}
