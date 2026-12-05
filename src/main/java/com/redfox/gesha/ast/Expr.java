package com.redfox.gesha.ast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public sealed interface Expr permits
        Expr.IntLiteral, Expr.LongLiteral, Expr.FloatLiteral, Expr.DoubleLiteral,
        Expr.Variable, Expr.Binary, Expr.CallExpr {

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

    record Binary(
            Expr expr1,
            BinaryOperator operator,
            Expr expr2
    ) implements Expr {}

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
    }
}
