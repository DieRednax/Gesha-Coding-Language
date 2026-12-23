package com.redfox.gesha.semantic.statics;

import com.redfox.gesha.ast.Expr;

import java.util.List;

public class SemanticStatics {
    public static boolean isByte(long value) {
        return value <= Byte.MAX_VALUE;
    }

    public static boolean isShort(long value) {
        return value <= Short.MAX_VALUE;
    }


    public static boolean isInt(Long v)  {
        try {
            int i = Math.toIntExact(v);
            return true;
        } catch (ArithmeticException e) {
            return false;
        }
    }

    public static boolean isFloat(Double v) {
        return v != null && Double.isFinite(v) && Math.abs(v) <= Float.MAX_VALUE;
    }

    public static List<Enum<?>> illegalBoolOperators() {
        return List.of(
                Expr.BinaryOperator.ADD,
                Expr.BinaryOperator.SUB,
                Expr.BinaryOperator.MUL,
                Expr.BinaryOperator.DIV,
                Expr.BinaryOperator.MOD,
                Expr.BinaryOperator.POW,
                Expr.BinaryOperator.RT,
                Expr.UnaryOperator.INCR,
                Expr.UnaryOperator.DECR,
                Expr.AssignmentOperator.ADD_ASS,
                Expr.AssignmentOperator.SUB_ASS,
                Expr.AssignmentOperator.MUL_ASS,
                Expr.AssignmentOperator.DIV_ASS
        );
    }
}
