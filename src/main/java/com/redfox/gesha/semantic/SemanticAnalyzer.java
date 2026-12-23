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
import lombok.NonNull;

import java.util.*;

public class SemanticAnalyzer {
    private final Map<String, List<VarSignature>> varSignatures = new HashMap<>();
    private final Map<String, List<ExprSignature>> exprSignatures = new HashMap<>();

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
        analyzeFunctions(classDecl.decls(), functionSignatures);

//        newClassDecl = new Decl.ClassDecl(classDecl.classType(), classDecl.name(), analyzeFunctions(classDecl.decls()));

//        newProgram = new Program(newClassDecl);

        return new ProgramSemantics(program, functionSignatures, varSignatures, exprSignatures);
    }

    public List<FunctionSignature> analyzeFunctionSignatures(@NonNull List<Decl.FunctionDecl> functionDecls) {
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
        functionSignatures.add(new FunctionSignature(
                "__printlni", Decl.Scope.PUBLIC, List.of(Decl.Type.INT), Decl.Type.VOID
        ));
        functionSignatures.add(new FunctionSignature(
                "__printlnl", Decl.Scope.PUBLIC, List.of(Decl.Type.LONG), Decl.Type.VOID
        ));
        functionSignatures.add(new FunctionSignature(
                "__printlnf", Decl.Scope.PUBLIC, List.of(Decl.Type.FLOAT), Decl.Type.VOID
        ));
        functionSignatures.add(new FunctionSignature(
                "__printlnd", Decl.Scope.PUBLIC, List.of(Decl.Type.DOUBLE), Decl.Type.VOID
        ));

        return functionSignatures;
    }

    public List<Decl.FunctionDecl> analyzeFunctions(
            @NonNull List<Decl.FunctionDecl> functionDecls, List<FunctionSignature> functionSignatures) {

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
            List<Stmt> stmts, @NonNull List<FunctionSignature> functionSignatures,
            FunctionSignature currentSignature, List<VarSignature> paramInputs) {

        List<FunctionSignature> nonCurrentFunctionSignatures = functionSignatures.stream().filter(functionSignature ->
            !functionSignature.equals(currentSignature)
        ).toList();
        List<VarSignature> vars = new ArrayList<>(List.copyOf(paramInputs));

        List<ExprSignature> exprSigList = new ArrayList<>();
        List<VarSignature> varSignatureList = new ArrayList<>();
        int i = 0;
        for (VarSignature paramInput : paramInputs) {
            if (paramInput.type() == Decl.Type.DOUBLE || paramInput.type() == Decl.Type.LONG) {
                varSignatureList.add(i++, paramInput);
                varSignatureList.add(null);
            } else varSignatureList.add(i, paramInput);

            i++;
        }

        for (Stmt stmt : stmts) {
            if (stmt instanceof Stmt.VarDeclStmt) { //vardecl stmts
                Decl.VariableDecl variableDecl = ((Stmt.VarDeclStmt) stmt).decl();

                VarSignature varSignature = new VarSignature(variableDecl.name(), variableDecl.type());

                analyzeAssExpr(variableDecl.init(), nonCurrentFunctionSignatures, vars, varSignature.type());

                vars.add(varSignature);

                if (varSignature.type() == Decl.Type.LONG || varSignature.type() == Decl.Type.DOUBLE) {
                    varSignatureList.add(i++, varSignature);
                    varSignatureList.add(null);
                } else varSignatureList.add(i, varSignature);
                i++;
            } else if (stmt instanceof Stmt.ReturnStmt(Expr expr, int line)) { //return stmts
                if (expr == null) {
                    if (currentSignature.returnType() != Decl.Type.VOID) {
                        throw new SemanticException(
                                String.format("Empty return statement does not match function (%s) return type (%s). (line %d)",
                                        currentSignature.name(), currentSignature.returnType().toString(), line)
                        );
                    }

                } else {
                    analyzeAssExpr(expr, nonCurrentFunctionSignatures, vars, currentSignature.returnType());
                }
            } else if (stmt instanceof Stmt.ExprStmt(Expr expr, int line)) { //expr stmts
                if (expr instanceof Expr.Assignment assignment) {
                    String assVarName = assignment.target().name();
                    Decl.Type assVarType = null;
                    for (VarSignature varSignature : vars) {
                        if (varSignature.name().equals(assVarName)) {
                            assVarType = varSignature.type();
                        }
                    }
                    if (assVarType == null) throw new SemanticException(String.format(
                            "No such variable: %s (line %d)",
                            assVarName, line
                    ));

                    checkIllegalOperatorsForType(assVarType, Decl.Type.BOOL, List.of(assignment.operator()),
                            SemanticStatics.illegalBoolOperators(), line);

                    Expr analyzeExpr = assignment.val();

                    analyzeAssExpr(analyzeExpr, nonCurrentFunctionSignatures, vars, assVarType);
                }
                ExprSignature pureSig = analyzePureExpr(expr, nonCurrentFunctionSignatures, vars);
                exprSigList.add(pureSig);
            }
        }

        varSignatures.put(currentSignature.name(), varSignatureList);
        exprSignatures.put(currentSignature.name(), exprSigList);

        return null;
    }

    public ExprSignature analyzePureExpr(Expr expr, List<FunctionSignature> functionSignatures, List<VarSignature> varSignatures) {
        Decl.Type computeType = null;

        List<Expr> exprValues = getExpressionValues(expr);
        List<Enum<?>> exprOperators = getExpressionOperators(expr);

        final String intType = "INT";
        final String floatType = "FLOAT";
        final String charType = "CHAR";
        final String boolType = "BOOL";
        boolean needLarge = false;

        String overType = null;

        for (Expr exprVal : exprValues) {
            if (exprVal instanceof Expr.IntLiteral(long value, int line)) {
                if (overType == null || overType.equals(intType)) {
                    overType = intType;
                } else throw new SemanticException(String.format(
                        "Expression value type (%s : %s) does not match rest of expression. (line %d)",
                        value, SemanticStatics.isInt(value) ? "int" : "long", line
                ));
                if (!needLarge) {
                    needLarge = !SemanticStatics.isInt(value);
                }
            } else if (exprVal instanceof Expr.FloatLiteral(double value, int line)) {
                if (overType == null || overType.equals(floatType)) {
                    overType = floatType;
                } else throw new SemanticException(String.format(
                        "Expression value type (%s : %s) does not match rest of expression. (line %d)",
                        value, SemanticStatics.isFloat(value) ? "float" : "double", line
                ));
                if (!needLarge) {
                    needLarge = !SemanticStatics.isFloat(value);
                }
            } else if (exprVal instanceof Expr.CharLiteral(char value, int line)) {
                if (overType == null || overType.equals(charType)) {
                    overType = charType;
                } else throw new SemanticException(String.format(
                        "Expression value type ('%s' : %s) does not match rest of expression. (line %d)",
                        value, "char", line
                ));
            } else if (exprVal instanceof Expr.BoolLiteral(boolean value, int line)) {
                if (overType == null || overType.equals(boolType)) {
                    overType = boolType;
                } else throw new SemanticException(String.format(
                        "Expression value type (%s : %s) does not match rest of expression. (line %d)",
                        value, "bool", line
                ));
            } else if (exprVal instanceof Expr.Variable(String name, int line)) {
                VarSignature varSignature = findVarSigForVariableExprVal(name, varSignatures, line);

                String overTypeForType = switch (varSignature.type()) {
                    case INT, LONG, BYTE, SHORT -> intType;
                    case FLOAT, DOUBLE -> floatType;
                    case CHAR -> charType;
                    case BOOL -> boolType;
                    default -> null;
                };

                if (overType == null || overType.equals(overTypeForType)) {
                    overType = overTypeForType;
                } else throw new SemanticException(String.format(
                        "Variable type ('%s' : %s) does not match rest of expression. (line %d)",
                        name, varSignature.type(), line
                ));
                needLarge = varSignature.type() == Decl.Type.DOUBLE || varSignature.type() == Decl.Type.LONG;
            } else if (exprVal instanceof Expr.CallExpr(String name, List<Expr> inputParams, int line)) {
                FunctionSignature functionSignature = findFuncSigForCallExpr(name, functionSignatures, line);

                String overTypeForType = switch (functionSignature.returnType()) {
                    case INT, LONG, BYTE, SHORT, CHAR, BOOL -> intType;
                    case FLOAT, DOUBLE -> floatType;
                    default -> null;
                };

                if (overType == null || overType.equals(overTypeForType)) {
                    overType = overTypeForType;
                } else throw new SemanticException(String.format(
                        "Function return type ('%s' : %s) does not match rest of expression. (line %d)",
                        name, functionSignature.returnType(), line
                ));
                needLarge = functionSignature.returnType() == Decl.Type.DOUBLE
                        || functionSignature.returnType() == Decl.Type.LONG;

                if (functionSignature.inputParamTypes().size() != inputParams.size()) throw new SemanticException(
                        String.format(
                                "Function call '%s' has %d parameters, while Function signature has %d parameters. (line %d)",
                                name,
                                inputParams.size(), functionSignature.inputParamTypes().size(), line
                        )
                );

                int i = 0;
                for (Expr param : inputParams) {
                    analyzeAssExpr(param, functionSignatures, varSignatures, functionSignature.inputParamTypes().get(i));
                    i++;
                }
            } else throw new SemanticException(String.format("Unknown expression value '%s' at line %d", exprVal, expr.line()));
        }

        computeType = switch (overType) {
            case intType -> needLarge ? Decl.Type.LONG : Decl.Type.INT;
            case floatType -> needLarge ? Decl.Type.DOUBLE : Decl.Type.FLOAT;
            case charType -> Decl.Type.CHAR;
            case boolType -> Decl.Type.BOOL;
            case null, default -> Decl.Type.VOID;
        };

        checkIllegalOperatorsForType(computeType, Decl.Type.BOOL, exprOperators, SemanticStatics.illegalBoolOperators(),
                expr.line());

        return new ExprSignature(computeType, expr);
    }

    public ExprSignature analyzeAssExpr(Expr expr, List<FunctionSignature> functionSignatures,
            List<VarSignature> varSignatures, Decl.Type expectedComputeType) {
        List<Expr> exprValues = getExpressionValues(expr);
        List<Enum<?>> exprOperators = getExpressionOperators(expr);

        for (Expr exprVal : exprValues) {
            if (exprVal instanceof Expr.IntLiteral(long value, int line)) {
                if (expectedComputeType != Decl.Type.INT && expectedComputeType != Decl.Type.LONG
                        && expectedComputeType != Decl.Type.BYTE && expectedComputeType != Decl.Type.SHORT) {
                    throw new SemanticException(
                            String.format(
                                    "Expression value type (%s : %s) does not match required type (%s) (line %d)",
                                    value, "byte/short/int/long", expectedComputeType, line
                            )
                    );
                }

                if (expectedComputeType == Decl.Type.BYTE) {
                    if (!SemanticStatics.isByte(value)) throw new SemanticException(String.format(
                            "Expression value type (%s : %s) does not match required type (%s) (line %d)",
                            value, "short/int/long", expectedComputeType, line
                    ));
                }
                if (expectedComputeType == Decl.Type.SHORT) {
                    if (!SemanticStatics.isShort(value)) throw new SemanticException(String.format(
                            "Expression value type (%s : %s) does not match required type (%s) (line %d)",
                            value, "int/long", expectedComputeType, line
                    ));
                }
                if (expectedComputeType == Decl.Type.INT) {
                    if (!SemanticStatics.isInt(value)) throw new SemanticException(String.format(
                            "Expression value type (%s : %s) does not match required type (%s) (line %d)",
                            value, "long", expectedComputeType, line
                    ));
                }
            } else if (exprVal instanceof Expr.FloatLiteral(double value, int line)) {
                if (expectedComputeType != Decl.Type.FLOAT && expectedComputeType != Decl.Type.DOUBLE) throw new SemanticException(
                        String.format(
                                "Expression value type (%s : %s) does not match required type (%s) (line %d)",
                                value, "float/double", expectedComputeType, line
                        )
                );

                if (expectedComputeType == Decl.Type.FLOAT) {
                    if (!SemanticStatics.isFloat(value)) throw new SemanticException(String.format(
                            "Expression value type (%s : %s) does not match required type (%s) (line %d)",
                            value, "double", expectedComputeType, line
                    ));
                }
            } else if (exprVal instanceof Expr.CharLiteral(char value, int line)) {
                if (expectedComputeType != Decl.Type.CHAR) {
                    throw new SemanticException(String.format(
                            "Expression value type ('%s' : %s) does not match required type (%s) (line %d)",
                            value, "char", expectedComputeType, line
                    ));
                }
            } else if (exprVal instanceof Expr.BoolLiteral(boolean value, int line)) {
                if (expectedComputeType != Decl.Type.BOOL) {
                    throw new SemanticException(String.format(
                            "Expression value type (%s : %s) does not match required type (%s) (line %d)",
                            value, "bool", expectedComputeType, line
                    ));
                }
            } else if (exprVal instanceof Expr.Variable(String name, int line)) {
                VarSignature varSignature = findVarSigForVariableExprVal(name, varSignatures, line);

                if (varSignature.type() != expectedComputeType) throw new SemanticException(String.format(
                        "Variable type ('%s' : %s) does not match required type (%s) (line %d)",
                        name, varSignature.type(), expectedComputeType, line
                ));
            } else if (exprVal instanceof Expr.CallExpr(String name, List<Expr> inputParams, int line)) {
                FunctionSignature functionSignature = findFuncSigForCallExpr(name, functionSignatures, line);

                if (functionSignature.returnType() != expectedComputeType) throw new SemanticException(String.format(
                        "Function return type ('%s' : %s) does not match required type (%s) (line %d)",
                        name, functionSignature.returnType(), expectedComputeType, line
                ));

                int i = 0;
                for (Expr param : inputParams) {
                    analyzeAssExpr(param, functionSignatures, varSignatures, functionSignature.inputParamTypes().get(i));
                    i++;
                }
            } else throw new SemanticException(String.format("Unknown expression value '%s' at line %d", exprVal, expr.line()));
        }

        checkIllegalOperatorsForType(expectedComputeType, Decl.Type.BOOL, exprOperators,
                SemanticStatics.illegalBoolOperators(), expr.line());

        //Future todo: other types' illegal operators

        return new ExprSignature(expectedComputeType, expr);
    }


    private @NonNull List<Expr> getExpressionValues(Expr expr) {
        List<Expr> values = new ArrayList<>();
        collectExpressionValues(expr, values);
        return values;
    }

    private @NonNull List<Enum<?>> getExpressionOperators(Expr expr) {
        List<Enum<?>> enums = new ArrayList<>();
        collectExpressionOperators(expr, enums);
        return enums;
    }

    private void collectExpressionValues(Expr expr, List<Expr> values) {
        if (expr == null) {
            return;
        }

        if (expr instanceof Expr.IntLiteral
                || expr instanceof Expr.FloatLiteral
                || expr instanceof Expr.CharLiteral
                || expr instanceof Expr.BoolLiteral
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

    private void collectExpressionOperators(Expr expr, List<Enum<?>> operators) {
        if (expr == null) {
            return;
        }

        if (expr instanceof Expr.Binary bin) {
            operators.add(bin.operator());
        } else if (expr instanceof Expr.Unary un) {
            operators.add(un.operator());
        } else if (expr instanceof Expr.Assignment ass) {
            operators.add(ass.operator());
        }
    }

    private @NonNull VarSignature findVarSigForVariableExprVal(String varName, @NonNull List<VarSignature> varSignatures, int line) {
        VarSignature varSignature = null;
        for (VarSignature variableSig : varSignatures) {
            if (variableSig.name().equals(varName)) {
                varSignature = variableSig;
            }
        }
        if (varSignature == null) throw new SemanticException(String.format(
                "No such variable '%s' (line %d)", varName, line
        ));

        return varSignature;
    }

    private @NonNull FunctionSignature findFuncSigForCallExpr(String funcName, @NonNull List<FunctionSignature> functionSignatures, int line) {
        FunctionSignature functionSignature = null;
        for (FunctionSignature funcSig : functionSignatures) {
            if (funcSig.name().equals(funcName)) {
                functionSignature = funcSig;
            }
        }
        if (functionSignature == null) throw new SemanticException(String.format(
                "No such function '%s' (line %d)", funcName, line
        ));

        return functionSignature;
    }

    private void checkIllegalOperatorsForType(Decl.Type expectedComputeType, Decl.Type type, @NonNull List<Enum<?>> operators,
                                              List<Enum<?>> illegalOperators, int line) {
        Set<Enum<?>> illegalOperatorSet = new HashSet<>(illegalOperators);
        List<Enum<?>> matches = operators.stream().filter(illegalOperatorSet::contains).toList();

        if (expectedComputeType == type) {
            if (!matches.isEmpty()) {
                throw new SemanticException(String.format(
                        "Illegal operators for type %s: %s at line %d",
                        type.toString(), matches, line
                ));
            }
        }
    }

}
