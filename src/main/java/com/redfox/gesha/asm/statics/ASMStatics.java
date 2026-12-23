package com.redfox.gesha.asm.statics;

import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;
import org.objectweb.asm.Type;

import static org.objectweb.asm.Opcodes.*;
import static org.objectweb.asm.Opcodes.ASTORE;
import static org.objectweb.asm.Opcodes.DSTORE;

public class ASMStatics {
    public static Type convertAstTypeToAsm(Decl.Type astType) {
        return switch (astType) {
            case INT, BYTE, SHORT, CHAR, BOOL -> Type.INT_TYPE;
            case LONG -> Type.LONG_TYPE;
            case FLOAT -> Type.FLOAT_TYPE;
            case DOUBLE -> Type.DOUBLE_TYPE;
            case VOID -> Type.VOID_TYPE;
            default -> throw new IllegalArgumentException();
        };
    }
    public static Type convertAstTypeToAsmForMethods(Decl.Type astType) {
        return switch (astType) {
            case INT -> Type.INT_TYPE;
            case LONG -> Type.LONG_TYPE;
            case FLOAT -> Type.FLOAT_TYPE;
            case DOUBLE -> Type.DOUBLE_TYPE;
            case BYTE -> Type.BYTE_TYPE;
            case SHORT -> Type.SHORT_TYPE;
            case CHAR -> Type.CHAR_TYPE;
            case BOOL -> Type.BOOLEAN_TYPE;
            case VOID -> Type.VOID_TYPE;
            default -> throw new IllegalArgumentException();
        };
    }

    public static int getReturnOpcodeForType(Decl.Type type) {
        return switch (type) {
            case INT, BYTE, SHORT, CHAR, BOOL -> IRETURN;
            case LONG -> LRETURN;
            case FLOAT -> FRETURN;
            case DOUBLE -> DRETURN;
            default -> ARETURN;
        };
    }
    public static int getStoreOpcodeForType(Decl.Type type) {
        return switch (type) {
            case INT, BYTE, SHORT, CHAR, BOOL -> ISTORE;
            case LONG -> LSTORE;
            case FLOAT -> FSTORE;
            case DOUBLE -> DSTORE;
            default -> ASTORE;
        };
    }
    public static int getLoadOpcodeForType(Decl.Type type) {
        return switch (type) {
            case INT, BYTE, SHORT, CHAR, BOOL -> ILOAD;
            case LONG -> LLOAD;
            case FLOAT -> FLOAD;
            case DOUBLE -> DLOAD;
            default -> ALOAD;
        };
    }

    public static int getOpcodeForBinOperationForType(Decl.Type type, Expr.BinaryOperator binaryOperator) {
        return switch (type) {
            case INT, BYTE, SHORT, CHAR -> switch (binaryOperator) {
                case ADD -> IADD;
                case SUB -> ISUB;
                case MUL -> IMUL;
                case DIV -> IDIV;
                case MOD -> IREM;
                default -> throw new IllegalStateException(
                        "Unsupported binary operator"
                );
            };
            case LONG -> switch (binaryOperator) {
                case ADD -> LADD;
                case SUB -> LSUB;
                case MUL -> LMUL;
                case DIV -> LDIV;
                case MOD -> LREM;
                default -> throw new IllegalStateException(
                        "Unsupported binary operator"
                );
            };
            case FLOAT -> switch (binaryOperator) {
                case ADD -> FADD;
                case SUB -> FSUB;
                case MUL -> FMUL;
                case DIV -> FDIV;
                case MOD -> FREM;
                default -> throw new IllegalStateException(
                        "Unsupported binary operator"
                );
            };
            case DOUBLE -> switch (binaryOperator) {
                case ADD -> DADD;
                case SUB -> DSUB;
                case MUL -> DMUL;
                case DIV -> DDIV;
                case MOD -> DREM;
                default -> throw new IllegalStateException(
                        "Unsupported binary operator"
                );
            };
            default -> throw new IllegalStateException(
                    "Unsupported binary expression type"
            );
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
