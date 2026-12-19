package com.redfox.gesha.semantic.statics;

public class SemanticStatics {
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
}
