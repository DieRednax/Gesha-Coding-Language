package com.redfox.gesha.precompiler;

public class Precompiler {

    private String src;

    public Precompiler(String src) {
        this.src = src;
    }

    public PrecompileOutputData precompile() {
        String precompiledCode;
        int lineOffset = -2;

        precompiledCode = String.format("""
                import java.lang.String;
                import java.lang.System;
                %s
                """, src);

        return PrecompileOutputData.builder()
                .outputSrc(precompiledCode)
                .lineOffset(lineOffset)
                .build();
    }
}
