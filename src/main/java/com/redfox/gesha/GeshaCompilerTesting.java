package com.redfox.gesha;

import com.redfox.gesha.asm.BytecodeGenerator;
import com.redfox.gesha.ast.AstPrinter;
import com.redfox.gesha.ast.Program;
import com.redfox.gesha.parser.Parser;
import com.redfox.gesha.precompiler.PrecompileOutputData;
import com.redfox.gesha.precompiler.Precompiler;
import com.redfox.gesha.semantic.SemanticAnalyzer;
import com.redfox.gesha.semantic.domain.ExprSignature;
import com.redfox.gesha.semantic.domain.FunctionSignature;
import com.redfox.gesha.semantic.domain.ProgramSemantics;
import com.redfox.gesha.semantic.domain.VarSignature;
import com.redfox.gesha.tokenizer.Lexer;
import com.redfox.gesha.tokenizer.Token;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

public class GeshaCompilerTesting {
    public static void test(String[] args) {
        if (2 > args.length) {
            System.err.println("At least 2 input params must be supplied. Instead present: ");
            System.err.println(Arrays.toString(args));
            return;
        }

        System.out.println("Param 0: " + args[0]);
        System.out.println("Param 1: " + args[1]);

        System.out.println("Reading src code...");
        String input;
        try {
            input = readInputFile(Paths.get(args[0]));
        } catch (IOException e) {
            System.err.println(e.getMessage());
            return;
        }

        System.out.println("Precompiling...");
        PrecompileOutputData precompiledSrc = new Precompiler(input).precompile();

        System.out.println("Lexing...");
        List<Token> tokens = new Lexer(precompiledSrc.getOutputSrc(), precompiledSrc.getLineOffset()).tokenize();
//        System.out.println("Tokens: ");
//        for (Token token : tokens) {
//            System.out.println(token.getTokenType() + ": " + token.getLexeme());
//        }

        StringBuilder tokensSB = new StringBuilder();
        int i = 1 + precompiledSrc.getLineOffset();
        for (Token token : tokens) {
            if (token.getLine() > i) {
                tokensSB.append("\n");
                i = token.getLine();
            }
            tokensSB
                    .append(token.getTokenType())
                    .append("(\"")
                    .append(token.getLexeme())
                    .append("\", ")
                    .append(token.getLiteral())
                    .append(", ")
                    .append(token.getLine())
                    .append(")");
            tokensSB.append(", ");

        }

//        Parser parser = new Parser(tokens);
//        System.out.println("Parsing...");
//        Program ast = parser.parseProgram();
//
//        SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer(ast);
//        System.out.println("Analyzing semantics...");
//        ProgramSemantics analyzedAstSemantics = semanticAnalyzer.analyze();
//        Program analyzedAst = analyzedAstSemantics.program();
//
//        StringBuilder programSemanticsString = new StringBuilder();
//        programSemanticsString.append("FunctionSignatures:\n");
//        for (FunctionSignature functionSignature : analyzedAstSemantics.functionSignatures()) {
//            programSemanticsString.append(functionSignature).append("\n");
//        }
//        programSemanticsString.append("\n\n=====================\nVarSignatures\n");
//        for (String functionName : analyzedAstSemantics.varSignatures().keySet()) {
//            programSemanticsString.append(functionName).append(":\n");
//            int j = 0;
//            for (VarSignature varSignature : analyzedAstSemantics.varSignatures().get(functionName)) {
//                programSemanticsString.append("\t").append(j).append(": ")
//                        .append(varSignature).append("\n");
//                j++;
//            }
//        }
//        programSemanticsString.append("\n\n=====================\nExprSignatures\n");
//        for (String functionName : analyzedAstSemantics.exprSignatures().keySet()) {
//            programSemanticsString.append(functionName).append(":\n");
//            for (ExprSignature exprSignature : analyzedAstSemantics.exprSignatures().get(functionName)) {
//                programSemanticsString.append("\t")
//                        .append(exprSignature).append("\n");
//            }
//        }
//
//        BytecodeGenerator bytecodeGenerator = new BytecodeGenerator(analyzedAstSemantics, true);
//        System.out.println("Generating bytecode...");
//        byte[] bytecode = bytecodeGenerator.generate();

        try {
            Path outPathTokens = Path.of(args[1] + "/tokens.rft");
            Path outPathPrecompiledSrc = Path.of(args[1] + "/precompiled.gesha");
            Path outASTTree = Path.of(args[1] + "/ast.rftree");
            Path outAnalyzedAstSemantics = Path.of(args[1] + "/analyzed.rfs");
            Path outAnalyzedASTTree = Path.of(args[1] + "/analyzed.rftree");
            Path outClassByteC = Path.of(args[1] + "/class.rsbytec");

            Path outClass = Path.of(args[1] + "/class.class");

            createOrWriteFileString(outPathPrecompiledSrc, precompiledSrc.getOutputSrc());
            createOrWriteFileString(outPathTokens, tokensSB.toString());
//            createOrWriteFileString(outASTTree, AstPrinter.print(ast));
//            createOrWriteFileString(outAnalyzedAstSemantics, programSemanticsString.toString());
//            createOrWriteFileString(outAnalyzedASTTree, AstPrinter.print(analyzedAst));
//
//            createOrWriteFile(outClass, bytecode);
//
//
//            Process process = new ProcessBuilder(
//                    "javap", "-v", "-p", outClass.toString()
//            )
//                    .redirectOutput(outClassByteC.toFile())
//                    .redirectError(ProcessBuilder.Redirect.INHERIT)
//                    .start();
//            int exitCode = process.waitFor();
//            if (exitCode != 0) {
//                throw new IOException("javap failed with exit code " + exitCode);
//            }
        } catch (IOException /*| InterruptedException*/ e) {
            e.printStackTrace();
        }
    }

    private static String readInputFile(Path filePath) throws IOException {
        return Files.readString(filePath);
    }
    private static void createOrWriteFileString(Path filePath, String content) throws IOException {
        Path parentDir = filePath.getParent();
        if (parentDir != null) Files.createDirectories(parentDir);
        if (Files.notExists(filePath)) Files.createFile(filePath);

        Files.writeString(filePath, content);
    }
    private static void createOrWriteFile(Path filePath, byte[] bytes) throws IOException {
        Path parentDir = filePath.getParent();
        if (parentDir != null) Files.createDirectories(parentDir);
        if (Files.notExists(filePath)) Files.createFile(filePath);

        Files.write(filePath, bytes);
    }
}
