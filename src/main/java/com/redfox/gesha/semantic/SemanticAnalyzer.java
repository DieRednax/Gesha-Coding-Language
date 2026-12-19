package com.redfox.gesha.semantic;

import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;
import com.redfox.gesha.ast.Program;
import com.redfox.gesha.ast.Stmt;
import com.redfox.gesha.semantic.domain.ExprSignature;
import com.redfox.gesha.semantic.domain.FunctionSignature;
import com.redfox.gesha.semantic.domain.ProgramSemantics;
import com.redfox.gesha.semantic.domain.VarSignature;
import com.redfox.gesha.semantic.statics.SemanticStatics;

import java.lang.reflect.Parameter;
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
        if (classDecl == null) throw new SemanticException("No class declaration found.");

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
//        int i = -paramInputs.size();
//        for (VarSignature paramInput : paramInputs) {
//            if (paramInput.type() == Decl.Type.DOUBLE || paramInput.type() == Decl.Type.LONG) {
//                i--;
//            }
//        }
        int i = 0;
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
                        throw new SemanticException(
                                String.format("Empty return statement does not match function (%s) return type (%s).",
                                        currentSignature.name(), currentSignature.returnType().toString())
                        );
                    }

                } else {
                    /*ExprSignature returnExpr = */
                    analyzeAssExpr(expr, nonCurrentFunctionSignatures, vars, currentSignature.returnType());
//                    if (currentSignature.returnType() != returnExpr.computeType()) {
//                        throw new SemanticException(
//                                String.format("Return statement type (%s) does not match function (%s) return type (%s).",
//                                        returnExpr.computeType().toString(), currentSignature.name(), currentSignature.returnType().toString())
//                        );
//                    }
                }
            } else if (stmt instanceof Stmt.ExprStmt(Expr expr)) { //expr stmts
                if (expr instanceof Expr.Assignment assignment) {
                    String assVarName = assignment.target().name();
                    Decl.Type assVarType = null;
                    for (VarSignature varSignature : vars) {
                        if (varSignature.name().equals(assVarName)) {
                            assVarType = varSignature.type();
                        }
                    }
                    if (assVarType == null) throw new SemanticException("No such variable: " + assVarName);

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
        Decl.Type computeType = null;

        List<Expr> exprValues = getExpressionValues(expr);
        final String intType = "INT";
        final String floatType = "FLOAT";
        boolean needLarge = false;

        String overType = null;

        for (Expr exprVal : exprValues) {
            if (exprVal instanceof Expr.IntLiteral(long value)) {
                if (overType == null || overType.equals(intType)) {
                    overType = intType;
                } else throw new SemanticException(String.format(
                        "Expression value type ('%s' : %s) does not match rest of expression.",
                        value, SemanticStatics.isInt(value) ? "int" : "long"
                ));
                if (!needLarge) {
                    needLarge = !SemanticStatics.isInt(value);
                }
            } else if (exprVal instanceof Expr.FloatLiteral(double value)) {
                if (overType == null || overType.equals(floatType)) {
                    overType = floatType;
                } else throw new SemanticException(String.format(
                        "Expression value type ('%s' : %s) does not match rest of expression.",
                        value, SemanticStatics.isFloat(value) ? "float" : "double"
                ));
                if (!needLarge) {
                    needLarge = !SemanticStatics.isFloat(value);
                }
            } else if (exprVal instanceof Expr.Variable(String name)) {
                VarSignature varSignature = null;
                for (VarSignature variableSig : varSignatures) {
                    if (variableSig.name().equals(name)) {
                        varSignature = variableSig;
                    }
                }
                if (varSignature == null) throw new SemanticException(String.format(
                        "No such variable '%s'", name
                ));
                String overTypeForType = switch (varSignature.type()) {
                    case INT, LONG -> intType;
                    case FLOAT, DOUBLE -> floatType;
                    default -> null;
                };

                if (overType == null || overType.equals(overTypeForType)) {
                    overType = overTypeForType;
                } else throw new SemanticException(String.format(
                        "Variable type ('%s' : %s) does not match rest of expression.",
                        name, varSignature.type()
                ));
                needLarge = varSignature.type() == Decl.Type.DOUBLE || varSignature.type() == Decl.Type.LONG;
            } else if (exprVal instanceof Expr.CallExpr(String name, List<Expr> inputParams)) {
                FunctionSignature functionSignature = null;
                for (FunctionSignature funcSig : functionSignatures) {
                    if (funcSig.name().equals(name)) {
                        functionSignature = funcSig;
                    }
                }
                if (functionSignature == null) throw new SemanticException(String.format(
                        "No such function '%s'", name
                ));

                String overTypeForType = switch (functionSignature.returnType()) {
                    case INT, LONG -> intType;
                    case FLOAT, DOUBLE -> floatType;
                    default -> null;
                };

                if (overType == null || overType.equals(overTypeForType)) {
                    overType = overTypeForType;
                } else throw new SemanticException(String.format(
                        "Function return type ('%s' : %s) does not match rest of expression.",
                        name, functionSignature.returnType()
                ));
                needLarge = functionSignature.returnType() == Decl.Type.DOUBLE
                        || functionSignature.returnType() == Decl.Type.LONG;

                if (functionSignature.inputParamTypes().size() != inputParams.size()) throw new SemanticException(
                        String.format("Function call '%s' has %d parameters, while Function signature has %d parameters",
                                name,
                                inputParams.size(), functionSignature.inputParamTypes().size()
                                )
                );

                int i = 0;
                for (Expr param : inputParams) {
                    analyzeAssExpr(param, functionSignatures, varSignatures, functionSignature.inputParamTypes().get(i));
                    i++;
                }
            } else throw new SemanticException(String.format("Unknown expression value '%s'", exprVal));
        }

        if (overType.equals(intType)) {
            computeType = needLarge ? Decl.Type.LONG : Decl.Type.INT;
        } else if (overType.equals(floatType)) {
            computeType = needLarge ? Decl.Type.DOUBLE : Decl.Type.FLOAT;
        }

        return new ExprSignature(computeType, expr);
    }

    public ExprSignature analyzeAssExpr(Expr expr, List<FunctionSignature> functionSignatures,
            List<VarSignature> varSignatures, Decl.Type expectedComputeType) {
        List<Expr> exprValues = getExpressionValues(expr);

        for (Expr exprVal : exprValues) {
            if (exprVal instanceof Expr.IntLiteral(long value)) {
                if (expectedComputeType != Decl.Type.INT && expectedComputeType != Decl.Type.LONG) throw new SemanticException(
                        String.format(
                                "Expression value type ('%s' : %s) does not match required type (%s)",
                                value, "int/long", expectedComputeType
                        )
                );

                if (expectedComputeType == Decl.Type.INT) {
                    if (!SemanticStatics.isInt(value)) throw new SemanticException(String.format(
                            "Expression value type ('%s' : %s) does not match required type (%s)",
                            value, "long", expectedComputeType
                    ));
                }
            } else if (exprVal instanceof Expr.FloatLiteral(double value)) {
                if (expectedComputeType != Decl.Type.FLOAT && expectedComputeType != Decl.Type.DOUBLE) throw new SemanticException(
                        String.format(
                                "Expression value type ('%s' : %s) does not match required type (%s)",
                                value, "float/double", expectedComputeType
                        )
                );

                if (expectedComputeType == Decl.Type.FLOAT) {
                    if (!SemanticStatics.isFloat(value)) throw new SemanticException(String.format(
                            "Expression value type ('%s' : %s) does not match required type (%s)",
                            value, "double", expectedComputeType
                    ));
                }
            } else if (exprVal instanceof Expr.Variable(String name)) {
                VarSignature varSignature = null;
                for (VarSignature variableSig : varSignatures) {
                    if (variableSig.name().equals(name)) {
                        varSignature = variableSig;
                    }
                }
                if (varSignature == null) throw new SemanticException(String.format(
                        "No such variable '%s'", name
                ));

                if (varSignature.type() != expectedComputeType) throw new SemanticException(String.format(
                        "Variable type ('%s' : %s) does not match required type (%s)",
                        name, varSignature.type(), expectedComputeType
                ));
            } else if (exprVal instanceof Expr.CallExpr(String name, List<Expr> inputParams)) {
                FunctionSignature functionSignature = null;
                for (FunctionSignature funcSig : functionSignatures) {
                    if (funcSig.name().equals(name)) {
                        functionSignature = funcSig;
                    }
                }
                if (functionSignature == null) throw new SemanticException(String.format(
                        "No such function '%s'", name
                ));

                if (functionSignature.returnType() != expectedComputeType) throw new SemanticException(String.format(
                        "Function return type ('%s' : %s) does not match required type (%s)",
                        name, functionSignature.returnType(), expectedComputeType
                ));

                int i = 0;
                for (Expr param : inputParams) {
                    analyzeAssExpr(param, functionSignatures, varSignatures, functionSignature.inputParamTypes().get(i));
                }
            } else throw new SemanticException(String.format("Unknown expression value '%s'", exprVal));
        }

        return new ExprSignature(expectedComputeType, expr);
    }


    private List<Expr> getExpressionValues(Expr expr) {
        List<Expr> values = new ArrayList<>();
        collectExpressionValues(expr, values);
        return values;
    }

    private void collectExpressionValues(Expr expr, List<Expr> values) {
        if (expr == null) {
            return;
        }

        if (expr instanceof Expr.IntLiteral
                || expr instanceof Expr.FloatLiteral
                || expr instanceof Expr.Variable) {

            values.add(expr);

        } else if (expr instanceof Expr.CallExpr call) {

            // Include the function call itself.
            values.add(call);

            // Then inspect every argument.
//            for (Expr param : call.inputParams()) {
//                collectExpressionValues(param, values);
//            }

        } else if (expr instanceof Expr.Unary unary) {

            collectExpressionValues(unary.expr(), values);

        } else if (expr instanceof Expr.Binary binary) {

            collectExpressionValues(binary.expr1(), values);
            collectExpressionValues(binary.expr2(), values);

        } else if (expr instanceof Expr.Assignment assignment) {

            collectExpressionValues(assignment.target(), values);
            collectExpressionValues(assignment.val(), values);
        }
    }

}
