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

        precompiledCode = precompiledCode.replace("System.out.printlni", "__printlni");
        precompiledCode = precompiledCode.replace("System.out.printlnl", "__printlnl");
        precompiledCode = precompiledCode.replace("System.out.printlnf", "__printlnf");
        precompiledCode = precompiledCode.replace("System.out.printlnd", "__printlnd");

        return PrecompileOutputData.builder()
                .outputSrc(precompiledCode)
                .lineOffset(lineOffset)
                .build();
    }
}
