package com.redfox.gesha.semantic;

import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;
import com.redfox.gesha.ast.Program;
import com.redfox.gesha.ast.Stmt;
import com.redfox.gesha.semantic.domain.ExprSignature;
import com.redfox.gesha.semantic.domain.FunctionSignature;
import com.redfox.gesha.semantic.domain.ProgramSemantics;
import com.redfox.gesha.semantic.domain.VarSignature;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SemanticAnalyzer {
    private final Map<String, Map<Integer, VarSignature>> varSignatures = new HashMap<>();

    private final Program program;

    public SemanticAnalyzer(Program program) {
        this.program = program;
    }

    public ProgramSemantics analyze() {
//        Program newProgram;
//        Decl.ClassDecl newClassDecl;

        List<FunctionSignature> functionSignatures;

        Decl.ClassDecl classDecl = program.classDecl();
        if (classDecl == null) throw new SemanticError("No class declaration found.");

        functionSignatures = analyzeFunctionSignatures(classDecl.decls());
        System.out.println("function signatures: \n" + functionSignatures + "\n------------------\n");
        analyzeFunctions(classDecl.decls(), functionSignatures);

//        newClassDecl = new Decl.ClassDecl(classDecl.classType(), classDecl.name(), analyzeFunctions(classDecl.decls()));

//        newProgram = new Program(newClassDecl);

        return new ProgramSemantics(program, functionSignatures, varSignatures);
    }

    public List<FunctionSignature> analyzeFunctionSignatures(List<Decl.FunctionDecl> functionDecls) {
        List<FunctionSignature> functionSignatures = new ArrayList<>();

        for (Decl.FunctionDecl functionDecl : functionDecls) {
            List<Decl.Type> inputParams = new ArrayList<>();
            for (Decl.FunctionParam functionParam : functionDecl.params()) {
                inputParams.add(functionParam.type());
            }

            functionSignatures.add(new FunctionSignature(
                    functionDecl.name(), functionDecl.scope(), inputParams, functionDecl.type()
            ));
        }

        return functionSignatures;
    }

    public List<Decl.FunctionDecl> analyzeFunctions(
            List<Decl.FunctionDecl> functionDecls, List<FunctionSignature> functionSignatures) {

        int i = 0;
        for (Decl.FunctionDecl functionDecl : functionDecls) {
            FunctionSignature currentSignature = functionSignatures.get(i);
            List<VarSignature> paramInputs = functionDecl.params().stream().map(param ->
                new VarSignature(param.name(), param.type())
            ).toList();

            analyzeFunction(functionDecl.stmts(), functionSignatures, currentSignature, paramInputs);

            i++;
        }

        return null;
    }

    public List<Stmt> analyzeFunction(
            List<Stmt> stmts, List<FunctionSignature> functionSignatures,
            FunctionSignature currentSignature, List<VarSignature> paramInputs) {

        List<FunctionSignature> nonCurrentFunctionSignatures = functionSignatures.stream().filter(functionSignature ->
            !functionSignature.equals(currentSignature)
        ).toList();
        List<VarSignature> vars = new ArrayList<>(List.copyOf(paramInputs));

        Map<Integer, VarSignature> varSignatureMap = new HashMap<>();
        int i = -paramInputs.size();
        for (VarSignature paramInput : paramInputs) {
            if (paramInput.type() == Decl.Type.DOUBLE || paramInput.type() == Decl.Type.LONG) {
                i--;
            }
        }
        for (VarSignature paramInput : paramInputs) {
            if (paramInput.type() == Decl.Type.DOUBLE || paramInput.type() == Decl.Type.LONG) {
                varSignatureMap.put(i++, paramInput);
            } else varSignatureMap.put(i, paramInput);

            i++;
        }

        for (Stmt stmt : stmts) {
            if (stmt instanceof Stmt.VarDeclStmt) { //vardecl stmts
                Decl.VariableDecl variableDecl = ((Stmt.VarDeclStmt) stmt).decl();

                VarSignature varSignature = new VarSignature(variableDecl.name(), variableDecl.type());
                vars.add(varSignature);

                if (varSignature.type() == Decl.Type.LONG || varSignature.type() == Decl.Type.DOUBLE) {
                    varSignatureMap.put(i++, varSignature);
                } else varSignatureMap.put(i, varSignature);

                analyzeAssExpr(variableDecl.init(), nonCurrentFunctionSignatures, vars, varSignature.type());
            } else if (stmt instanceof Stmt.ReturnStmt(Expr expr)) { //return stmts
                if (expr == null) {
                    if (currentSignature.returnType() != Decl.Type.VOID) {
                        throw new SemanticError(
                                String.format("Empty return statement does not match function (%s) return type (%s).",
                                        currentSignature.name(), currentSignature.returnType().toString())
                        );
                    }

                } else {
                    ExprSignature returnExpr = analyzePureExpr(expr, nonCurrentFunctionSignatures, vars);
                    if (currentSignature.returnType() != returnExpr.computeType()) {
                        throw new SemanticError(
                                String.format("Return statement type (%s) does not match function (%s) return type (%s).",
                                        returnExpr.computeType().toString(), currentSignature.name(), currentSignature.returnType().toString())
                        );
                    }
                }
            } else if (stmt instanceof Stmt.ExprStmt(Expr expr)) {
                if (expr instanceof Expr.Assignment assignment) {
                    String assVarName = assignment.target().name();
                    Decl.Type assVarType = null;
                    for (VarSignature varSignature : vars) {
                        if (varSignature.name().equals(assVarName)) {
                            assVarType = varSignature.type();
                        }
                    }
                    if (assVarType == null) throw new SemanticError("No such variable: " + assVarName);

                    Expr analyzeExpr = assignment.val();

                    analyzeAssExpr(analyzeExpr, nonCurrentFunctionSignatures, vars, assVarType);
                }
                analyzePureExpr(expr, nonCurrentFunctionSignatures, vars);
            }
            i++;
        }

        varSignatures.put(currentSignature.name(), varSignatureMap);

        return null;
    }

    public ExprSignature analyzePureExpr(Expr expr, List<FunctionSignature> functionSignatures, List<VarSignature> varSignatures) {


        return null;
    }

    public ExprSignature analyzeAssExpr(Expr expr, List<FunctionSignature> functionSignatures,
            List<VarSignature> varSignatures, Decl.Type expectedComputeType) {


        return null;
    }
}
