package com.redfox.gesha.parser.statics;

import com.redfox.gesha.tokenizer.TokenType;

import java.util.List;

public class ParserStatics {
    public static List<String> classDeclKeywords() {
        return List.of(
                "module"
        );
    }

    public static List<String> functionAccScopeKeywords() {
        return List.of(
                "public",
                "private"
        );
    }

    public static List<String> functionTypes() {
        return List.of(
                "int",
                "long",
                "float",
                "double",
                "byte",
                "short",
                "char",
                "bool",
                "void"
        );
    }

    public static List<String> varTypes() {
        return List.of(
                "int",
                "long",
                "float",
                "double",
                "byte",
                "short",
                "char",
                "bool"
        );
    }

    public static List<String> boolKeywords() {
        return List.of(
                "true",
                "false"
        );
    }

    public static List<TokenType> assignmentOperators() {
        return List.of(
                TokenType.ASSIGN_EQ,
                TokenType.ASSIGN_ADD,
                TokenType.ASSIGN_SUB,
                TokenType.ASSIGN_MUL,
                TokenType.ASSIGN_DIV
        );
    }

    public static List<TokenType> unaryOperators() {
        return List.of(
                TokenType.OPERATOR_INC,
                TokenType.OPERATOR_DEC
        );
    }

    public static boolean isInteger(String str) {
        if (str == null) {
            return false;
        }
        try {
            Long.parseLong(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isFloat(String str) {
        if (str == null) {
            return false;
        }
        try {
            Double.parseDouble(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

}
