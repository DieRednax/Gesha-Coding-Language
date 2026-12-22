package com.redfox.gesha.ast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public sealed interface Decl permits
        Decl.ClassDecl ,Decl.FunctionDecl, Decl.VariableDecl {

    int line();

    record ClassDecl(ClassType classType, String name, List<Decl.FunctionDecl> decls, int line) implements Decl {
        public ClassDecl {
            decls = List.copyOf(decls);
        }
    }

    record FunctionParam(Type type, String name) {}
    record FunctionDecl(Scope scope, Type type, String name, List<FunctionParam> params, List<Stmt> stmts, int line) implements Decl {
        public FunctionDecl {
            params = List.copyOf(params);
            stmts = List.copyOf(stmts);
        }
    }

    record VariableDecl(Type type, String name, Expr init, int line) implements Decl {}

    enum Type {
        VOID("void"),

        INT("int"),
        LONG("long"),
        FLOAT("float"),
        DOUBLE("double"),

        BYTE("byte"),
        SHORT("short"),
        CHAR("char"),
        BOOL("bool");

        private String lexeme;
        private static Map<String, Type> LEXEME_MAP = new HashMap<>();

        static {
            for (Type type : values()) {
                LEXEME_MAP.put(type.lexeme, type);
            }
        }

        Type(String lexeme) {
            this.lexeme = lexeme;
        }

        public static Type getTypeForLexeme(String lexeme) {
            Type type = LEXEME_MAP.get(lexeme);
            if (type == null) {
                throw new IllegalArgumentException("Unkown type lexeme: " + lexeme);
            }
            return type;
        }

        @Override
        public String toString() {
            return lexeme;
        }
    }

    enum Scope {
        PUBLIC("public"),
        PRIVATE("private");

        private String lexeme;
        private static Map<String, Scope> LEXEME_MAP = new HashMap<>();

        Scope(String lexeme) {
            this.lexeme = lexeme;
        }

        static {
            for (Scope scope : values()) {
                LEXEME_MAP.put(scope.lexeme, scope);
            }
        }

        public static Scope getScopeForLexeme(String lexeme) {
            Scope scope = LEXEME_MAP.get(lexeme);
            if (scope == null) {
                throw new IllegalArgumentException("Unkown scope lexeme: " + lexeme);
            }
            return scope;
        }
    }

    enum ClassType {
        MODULE("module");

        private String lexeme;
        private static Map<String, ClassType> LEXEME_MAP = new HashMap<>();

        ClassType(String lexeme) {
            this.lexeme = lexeme;
        }

        static {
            for (ClassType classType : values()) {
                LEXEME_MAP.put(classType.lexeme, classType);
            }
        }

        public static ClassType getClassTypeForLexeme(String lexeme) {
            ClassType classType = LEXEME_MAP.get(lexeme);
            if (classType == null) {
                throw new IllegalArgumentException("Unkown class type lexeme: " + lexeme);
            }
            return classType;
        }
    }
}
