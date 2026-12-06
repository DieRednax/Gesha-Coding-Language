package com.redfox.gesha.ast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public sealed interface Expr permits
        Expr.IntLiteral, Expr.LongLiteral, Expr.FloatLiteral, Expr.DoubleLiteral,
        Expr.Variable, Expr.Unary, Expr.Binary, Expr.CallExpr, Expr.Assignment {

    record IntLiteral(int value) implements Expr {}
    record LongLiteral(long value) implements Expr {}
    record FloatLiteral(float value) implements Expr {}
    record DoubleLiteral(double value) implements Expr {}

    record Variable(String name) implements Expr {}

    record CallExpr(String name, List<Expr> inputParams) implements Expr {
        public CallExpr {
            inputParams = List.copyOf(inputParams);
        }
    }

    record Unary(UnaryOperator operator, Expr expr, boolean postfix) implements Expr {}

    record Binary(
            Expr expr1,
            BinaryOperator operator,
            Expr expr2
    ) implements Expr {}

    record Assignment(Expr.Variable target, AssignmentOperator operator, Expr val) implements Expr {}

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
    }
}
