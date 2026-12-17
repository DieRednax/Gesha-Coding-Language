package com.redfox.gesha.precompiler;

public class Precompiler {

    private String src;

    public Precompiler(String src) {
        this.src = src;
    }

    public PrecompileOutputData precompile() {
        String precompiledCode;
        int lineOffset = 0;

        precompiledCode = String.format("""
                %s
                """, src); //import java.lang.System; \n import java.lang.String;

        precompiledCode = precompiledCode.replace("System.out.println", "__println");

        return PrecompileOutputData.builder()
                .outputSrc(precompiledCode)
                .lineOffset(lineOffset)
                .build();
    }
}
