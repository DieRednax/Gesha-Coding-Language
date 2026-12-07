package com.redfox.gesha.parser.statics;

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
                "void"
        );
    }

    public static List<String> varTypes() {
        return List.of(
                "int",
                "long",
                "float",
                "double"
        );
    }
}
