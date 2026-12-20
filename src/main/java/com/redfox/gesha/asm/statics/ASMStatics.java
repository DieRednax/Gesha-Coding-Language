package com.redfox.gesha.asm.statics;

import com.redfox.gesha.ast.Decl;
import org.objectweb.asm.Type;

public class ASMStatics {
    public static Type convertAstTypeToAsm(Decl.Type astType) {
        return switch (astType) {
            case INT -> Type.INT_TYPE;
            case LONG -> Type.LONG_TYPE;
            case FLOAT -> Type.FLOAT_TYPE;
            case DOUBLE -> Type.DOUBLE_TYPE;
            case VOID -> Type.VOID_TYPE;
        };
    }


    public static boolean intIsIconst(int integer) {
        return integer > -2 && integer < 6;
    }
    public static boolean intIsByte(int integer) {
        return integer >= Byte.MIN_VALUE && integer <= Byte.MAX_VALUE;
    }
    public static boolean intIsShort(int integer) {
        return integer >= Short.MIN_VALUE && integer <= Short.MAX_VALUE;
    }
}
