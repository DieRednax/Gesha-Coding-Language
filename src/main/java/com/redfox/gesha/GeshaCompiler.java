package com.redfox.gesha;

import com.redfox.gesha.ast.*;
import com.redfox.gesha.parser.Parser;
import com.redfox.gesha.precompiler.PrecompileOutputData;
import com.redfox.gesha.precompiler.Precompiler;
import com.redfox.gesha.semantic.SemanticAnalyzer;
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

        Parser parser = new Parser(tokens);
        System.out.println("Parsing...");
        Program ast = parser.parseProgram();

        SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer(ast);
        System.out.println("Analyzing semantics...");
        ProgramSemantics analyzedAstSemantics = semanticAnalyzer.analyze();
        Program analyzedAst = analyzedAstSemantics.program();

        StringBuilder programSemanticsString = new StringBuilder();
        programSemanticsString.append("FunctionSignatures:\n");
        for (FunctionSignature functionSignature : analyzedAstSemantics.functionSignatures()) {
            programSemanticsString.append(functionSignature).append("\n");
        }
        programSemanticsString.append("\n\n=====================\nVarSignatures\n");
        for (String functionName : analyzedAstSemantics.varSignatures().keySet()) {
            programSemanticsString.append(functionName).append(":\n");
            Map<Integer, VarSignature> sortedVarMap = new TreeMap<>(analyzedAstSemantics.varSignatures().get(functionName));
            for (Integer byteKey : sortedVarMap.keySet()) {
                programSemanticsString.append("\t").append(byteKey).append(": ")
                        .append(sortedVarMap.get(byteKey)).append("\n");
            }
        }
        // AST tree test
/*
        Program testProgram = new Program(new Decl.ClassDecl(Decl.ClassType.MODULE, "Main", List.of(
                new Decl.FunctionDecl(Decl.Scope.PUBLIC, Decl.Type.VOID, "main", List.of(), List.of(
                        new Stmt.VarDeclStmt(
                                new Decl.VariableDecl(Decl.Type.INT, "result", new Expr.CallExpr(
                                        "add", List.of(
                                                new Expr.IntLiteral(2), new Expr.IntLiteral(3)
                                )
                                ))
                        ),
                        new Stmt.ExprStmt(new Expr.CallExpr("System.out.println", List.of(
                                new Expr.Variable("result")
                        ))),
                        new Stmt.ExprStmt(new Expr.Assignment(
                                new Expr.Variable("result"),
                                Expr.AssignmentOperator.ADD_ASS, new Expr.IntLiteral(3)
                        ))
                )),
                new Decl.FunctionDecl(Decl.Scope.PRIVATE, Decl.Type.INT, "add", List.of(
                        new Decl.FunctionParam(Decl.Type.INT, "p1"),
                        new Decl.FunctionParam(Decl.Type.INT, "p2")
                ), List.of(
                        new Stmt.ReturnStmt(new Expr.Binary(
                                new Expr.Variable("p1"),
                                Expr.BinaryOperator.ADD,
                                new Expr.Variable("p2")
                        ))
                ))
        )));
*/

        try {
            Path outPathTokens = Path.of(args[1] + "/tokens.rft");
            Path outPathPrecompiledSrc = Path.of(args[1] + "/precompiled.gesha");
            Path outASTTree = Path.of(args[1] + "/ast.rftree");
            Path outAnalyzedAstSemantics = Path.of(args[1] + "/analyzed.rfs");
            Path outAnalyzedASTTree = Path.of(args[1] + "/analyzed.rftree");

            createOrWriteFile(outPathPrecompiledSrc, precompiledSrc.getOutputSrc());
            createOrWriteFile(outPathTokens, tokensSB.toString());
            createOrWriteFile(outASTTree, AstPrinter.print(ast));
            createOrWriteFile(outAnalyzedAstSemantics, programSemanticsString.toString());
            createOrWriteFile(outAnalyzedASTTree, AstPrinter.print(analyzedAst));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static String readInputFile(Path filePath) throws IOException {
        return Files.readString(filePath);
    }
    private static void createOrWriteFile(Path filePath, String content) throws IOException {
        Path parentDir = filePath.getParent();
        if (parentDir != null) Files.createDirectories(parentDir);
        if (Files.notExists(filePath)) Files.createFile(filePath);

        Files.writeString(filePath, content);
    }
}
