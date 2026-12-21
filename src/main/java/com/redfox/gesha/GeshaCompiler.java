package com.redfox.gesha;

import com.redfox.gesha.asm.BytecodeGenerator;
import com.redfox.gesha.ast.*;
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
import java.util.Map;
import java.util.TreeMap;

public class GeshaCompiler {
    public static void main(String[] args) {
        boolean genDebugTables = false;
        if (args.length == 3) {
            if (args[2].equals("-t") || args[2].equals("--test")) {
                GeshaCompilerTesting.test(new String[] {args[0], args[1]});
                return;
            } else if (args[2].equals("-gt") || args[2].equals("--generate-tables")) {
                genDebugTables = true;
            }
        }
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

        Parser parser = new Parser(tokens);
        System.out.println("Parsing...");
        Program ast = parser.parseProgram();

        SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer(ast);
        System.out.println("Analyzing semantics...");
        ProgramSemantics analyzedAstSemantics = semanticAnalyzer.analyze();

        BytecodeGenerator bytecodeGenerator = new BytecodeGenerator(analyzedAstSemantics, genDebugTables);
        System.out.println("Generating bytecode...");
        byte[] bytecode = bytecodeGenerator.generate();

        try {
            Path outClass = Path.of(args[1] + "/" + ast.classDecl().name() + ".class");

            createOrWriteFile(outClass, bytecode);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static String readInputFile(Path filePath) throws IOException {
        return Files.readString(filePath);
    }
    private static void createOrWriteFile(Path filePath, byte[] bytes) throws IOException {
        Path parentDir = filePath.getParent();
        if (parentDir != null) Files.createDirectories(parentDir);
        if (Files.notExists(filePath)) Files.createFile(filePath);

        Files.write(filePath, bytes);
    }
}
