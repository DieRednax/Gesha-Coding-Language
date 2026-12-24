package com.redfox.gesha.asm;

import com.redfox.gesha.asm.statics.ASMStatics;
import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;
import com.redfox.gesha.ast.Program;
import com.redfox.gesha.ast.Stmt;
import com.redfox.gesha.semantic.domain.ExprSignature;
import com.redfox.gesha.semantic.domain.FunctionSignature;
import com.redfox.gesha.semantic.domain.ProgramSemantics;
import com.redfox.gesha.semantic.domain.VarSignature;
import lombok.NonNull;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.List;

import static org.objectweb.asm.Opcodes.*;

public class BytecodeGenerator {
    private final ProgramSemantics programSemantics;
    private final boolean generateDebugTables;

    private final Program ast;
    private final ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);

    public BytecodeGenerator(@NonNull ProgramSemantics programSemantics, boolean generateDebugTables) {
        this.programSemantics = programSemantics;
        this.ast = programSemantics.program();

        this.generateDebugTables = generateDebugTables;
    }

    public byte[] generate() {
        Decl.ClassDecl classDecl = ast.classDecl();

        cw.visit(
                V25,
                ACC_PUBLIC | ACC_SUPER,
                classDecl.name(),
                null,
                "java/lang/Object",
                null
        );

        for (Decl.FunctionDecl functionDecl : classDecl.decls()) {
            visitMethod(functionDecl);
        }

        return cw.toByteArray();
    }

    private void visitMethod(Decl.FunctionDecl functionDecl) {
        List<VarSignature> varSignatures = programSemantics.varSignatures().get(functionDecl.name());

        int accScope = switch (functionDecl.scope()) {
            case PUBLIC -> ACC_PUBLIC;
            case PRIVATE -> ACC_PRIVATE;
        };

        int acc = ast.classDecl().classType() == Decl.ClassType.MODULE ? ACC_STATIC : 0; //always ACC_STATIC

        List<Type> parameterTypes = functionDecl.params().stream().map(functionParam ->
                ASMStatics.convertAstTypeToAsmForMethods(functionParam.type())
        ).toList();
        if (functionDecl.name().equals("main") && functionDecl.params().isEmpty()) {
            parameterTypes = List.of(Type.getType("[Ljava/lang/String;"));
        }

        String descriptor = Type.getMethodDescriptor(
                ASMStatics.convertAstTypeToAsmForMethods(functionDecl.type()), parameterTypes.toArray(new Type[0])
        );

        //Generate varStartLabels
        List<Label> varStartLabels = new ArrayList<>();
        List<VarSignature> paramSignatures = new ArrayList<>();

        for (VarSignature varSignature : varSignatures) {
            for (Decl.FunctionParam functionParam : functionDecl.params()) {
                if (functionParam.name().equals(varSignature.name())) paramSignatures.add(varSignature);
            }

            if (varSignature == null) {
                varStartLabels.add(null);
            } else {
                varStartLabels.add(new Label());
            }
        }

//        Label start = new Label();
        Label mainArgsGenStart = new Label();
        Label mainArgsGenEnd = new Label();
        Label end = new Label();

        MethodVisitor mv = cw.visitMethod(
            accScope | acc,
                functionDecl.name(),
                descriptor,
                null,
                null
        );


        mv.visitCode();
//        mv.visitLabel(start);

        for (VarSignature paramSignature : paramSignatures) {
            mv.visitLabel(varStartLabels.get(varSignatures.indexOf(paramSignature)));
        }

        if (functionDecl.name().equals("main") && functionDecl.params().isEmpty()) {
            mv.visitLabel(mainArgsGenStart);
            mv.visitLabel(mainArgsGenEnd);
        }

        for (Stmt stmt : functionDecl.stmts()) {
            generateStmt(stmt, mv, varSignatures, functionDecl, varStartLabels);
        }

        mv.visitLabel(end);

        if (generateDebugTables) {
            int i = 0;
            if (functionDecl.name().equals("main") && functionDecl.params().isEmpty()) {
                mv.visitLocalVariable("args$generated$", "[Ljava.lang.String;",
                        null, mainArgsGenStart, mainArgsGenEnd, 0);
            }
            for (VarSignature varSignature : varSignatures) {
                if (varSignature != null) {
                    mv.visitLocalVariable(
                            varSignature.name(),
                            ASMStatics.convertAstTypeToAsmForMethods(varSignature.type()).getDescriptor(),
                            null,
                            varStartLabels.get(i), end,
                            varSignatures.indexOf(new VarSignature(varSignature.name(), varSignature.type()))
                    );
                }
                i++;
            }
        }

        mv.visitMaxs(0, 0);
        mv.visitEnd();

    }

    private void generateStmt(Stmt stmt, MethodVisitor mv, List<VarSignature> varSignatures, Decl.FunctionDecl functionDecl,
                              List<Label> varStartLabels) {
        if (generateDebugTables) {
            Label lineLabel = new Label();
            mv.visitLabel(lineLabel);
            mv.visitLineNumber(stmt.line(), lineLabel);
        }

        if (stmt instanceof Stmt.ReturnStmt(Expr expr, int line)) {
            if (expr == null) {
                mv.visitInsn(RETURN);
            } else {
                generateExpr(expr, mv, varSignatures, functionDecl.type());
                int opcode = ASMStatics.getReturnOpcodeForType(functionDecl.type());
                mv.visitInsn(opcode);
            }
        } else if (stmt instanceof Stmt.VarDeclStmt(Decl.VariableDecl decl, int line)) {
            generateVarDecl(decl, mv, varSignatures, varStartLabels);
        } else if (stmt instanceof Stmt.ExprStmt(Expr expr, int line)) {
            ExprSignature exprSignature = null;
            for (ExprSignature exprSig : programSemantics.exprSignatures().get(functionDecl.name())) {
                if (exprSig.expr().equals(expr)) {
                    exprSignature = exprSig;
                }
            }
            if (exprSignature == null || exprSignature.computeType() == Decl.Type.VOID || expr instanceof Expr.Assignment) {
                generateExpr(expr, mv, varSignatures, Decl.Type.VOID);
            } else {
                generateExpr(expr, mv, varSignatures, exprSignature.computeType());
                mv.visitInsn(POP);
            }
        }
    }

    private void generateVarDecl(Decl.VariableDecl varDecl, MethodVisitor mv, List<VarSignature> varSignatures,
                                 List<Label> varStartLabels) {
        generateExpr(varDecl.init(), mv, varSignatures, varDecl.type());

        int opcode = ASMStatics.getStoreOpcodeForType(varDecl.type());

        int varSigIndex = varSignatures.indexOf(new VarSignature(varDecl.name(), varDecl.type()));

        mv.visitVarInsn(opcode, varSigIndex);
        mv.visitLabel(varStartLabels.get(varSigIndex));
    }

    private void generateExpr(Expr expr, MethodVisitor mv, List<VarSignature> varSignatures, Decl.Type requiredType) {
        if (isExprVal(expr)) {
            generateExprVal(expr, mv, varSignatures, requiredType);
        } else if (expr instanceof Expr.Binary binary) {
            generateBinExpr(binary, mv, varSignatures, requiredType);
        } else if (expr instanceof Expr.Assignment assignment) {
            generateAssExpr(assignment, mv, varSignatures);
        } else if (expr instanceof Expr.Unary unary) {
            generateUnaryExpr(unary, mv, varSignatures);
        }
    }

    private void generateAssExpr(Expr.Assignment expr, MethodVisitor mv, @NonNull List<VarSignature> varSignatures) {
        VarSignature varSignature = getVarSigInVarSigList(varSignatures, expr.target().name());
        int index = varSignatures.indexOf(varSignature);

        int storeOpcode = ASMStatics.getStoreOpcodeForType(varSignature.type());

        switch (expr.operator()) {
            case ASSIGN -> {
                generateExpr(expr.val(), mv, varSignatures, varSignature.type());
                mv.visitVarInsn(storeOpcode, index);
            }
            case ADD_ASS ->
                updateVar(mv, varSignature.type(), Expr.BinaryOperator.ADD, index, expr.val(), varSignatures);
            case SUB_ASS ->
                updateVar(mv, varSignature.type(), Expr.BinaryOperator.SUB, index, expr.val(), varSignatures);
            case MUL_ASS ->
                updateVar(mv, varSignature.type(), Expr.BinaryOperator.MUL, index, expr.val(), varSignatures);
            case DIV_ASS ->
                updateVar(mv, varSignature.type(), Expr.BinaryOperator.DIV, index, expr.val(), varSignatures);
        }
    }

    private void generateUnaryExpr(Expr.Unary unary, MethodVisitor mv, List<VarSignature> varSignatures) {
        VarSignature varSignature = getVarSigInVarSigList(varSignatures, unary.expr().name());
        int index = varSignatures.indexOf(varSignature);

        Expr.BinaryOperator binOperator = switch (unary.operator()) {
            case INCR -> Expr.BinaryOperator.ADD;
            case DECR -> Expr.BinaryOperator.SUB;
        };

        int binOpcode = ASMStatics.getOpcodeForBinOperationForType(varSignature.type(), binOperator);
        int loadOpcode = ASMStatics.getLoadOpcodeForType(varSignature.type());
        int storeOpcode = ASMStatics.getStoreOpcodeForType(varSignature.type());

        if (binOpcode == IADD) {
            if (unary.postfix()) mv.visitVarInsn(ILOAD, index);
            mv.visitIincInsn(index, 1);
            if (!unary.postfix()) mv.visitVarInsn(ILOAD, index);

            return;
        } else if (binOpcode == ISUB) {
            if (unary.postfix()) mv.visitVarInsn(ILOAD, index);
            mv.visitIincInsn(index, -1);
            if (!unary.postfix()) mv.visitVarInsn(ILOAD, index);

            return;
        }

        int constOpcode = switch (varSignature.type()) {
            case INT -> ICONST_1;
            case LONG -> LCONST_1;
            case FLOAT -> FCONST_1;
            case DOUBLE -> DCONST_1;
            default -> throw new IllegalArgumentException();
        };

        mv.visitVarInsn(loadOpcode, index);
        if (unary.postfix()) {                //[var]
            mv.visitInsn(DUP);                //[var, var]
            mv.visitInsn(constOpcode);        //[var, var, 1]
            mv.visitInsn(binOpcode);          //[var, var+1]
                                              //[var]
        } else {
                                              //[var]
            mv.visitInsn(constOpcode);        //[var, 1]
            mv.visitInsn(binOpcode);          //[var+1]
            mv.visitInsn(DUP);                //[var+1, var+1]
        }                                     //[var+1]
        mv.visitVarInsn(storeOpcode, index);
    }

    private void generateBinExpr(Expr.Binary binary, MethodVisitor mv, List<VarSignature> varSignatures,
                                 Decl.Type requiredType) {

        if (binary.operator() == Expr.BinaryOperator.RT) {
            int const1Opcode = DCONST_1;

            boolean sqrt = false;
            if (binary.expr1() instanceof Expr.IntLiteral(long value, int line)) {
                sqrt = value == 2 ;
            }
            if (binary.expr1() instanceof Expr.FloatLiteral(double value, int line)) {
                sqrt = value == 2;
            }

            if (requiredType == Decl.Type.DOUBLE) {
                generateExpr(binary.expr2(), mv, varSignatures, requiredType);
                if (sqrt) {
                    mv.visitMethodInsn(INVOKESTATIC, "java/lang/Math",
                            "sqrt", "(D)D", false);

                } else {
                    mv.visitInsn(const1Opcode);
                    generateExpr(binary.expr1(), mv, varSignatures, requiredType);

                    mv.visitInsn(DDIV);

                    mv.visitMethodInsn(INVOKESTATIC, "java/lang/Math",
                            "pow", "(DD)D", false);
                }

            } else {
                int castOpcode2D;
                int castOpcodeD2;

                switch (requiredType) {
                    case INT, BYTE, SHORT, CHAR -> {
                        castOpcode2D = I2D;
                        castOpcodeD2 = D2I;
                    }
                    case LONG -> {
                        castOpcode2D = L2D;
                        castOpcodeD2 = D2L;
                    }
                    case FLOAT -> {
                        castOpcode2D = F2D;
                        castOpcodeD2 = D2F;
                    }
                    default -> throw new IllegalArgumentException();
                }

                generateExpr(binary.expr2(), mv, varSignatures, requiredType);
                mv.visitInsn(castOpcode2D);

                if (sqrt) {
                    mv.visitMethodInsn(INVOKESTATIC, "java/lang/Math",
                            "sqrt", "(D)D", false);
                } else {
                    mv.visitInsn(const1Opcode);

                    generateExpr(binary.expr1(), mv, varSignatures, requiredType);
                    mv.visitInsn(castOpcode2D);

                    mv.visitInsn(DDIV);

                    mv.visitMethodInsn(INVOKESTATIC, "java/lang/Math",
                            "pow", "(DD)D", false);
                }

                mv.visitInsn(castOpcodeD2);

            }

            return;
        }

        if (binary.operator() == Expr.BinaryOperator.POW) {
            if (requiredType == Decl.Type.DOUBLE) {
                generateExpr(binary.expr1(), mv, varSignatures, requiredType);
                generateExpr(binary.expr2(), mv, varSignatures, requiredType);

                mv.visitMethodInsn(INVOKESTATIC, "java/lang/Math",
                        "pow", "(DD)D", false);
            } else {
                int castOpcode2D;
                int castOpcodeD2;

                switch (requiredType) {
                    case INT, BYTE, SHORT, CHAR -> {
                        castOpcode2D = I2D;
                        castOpcodeD2 = D2I;
                    }
                    case LONG -> {
                        castOpcode2D = L2D;
                        castOpcodeD2 = D2L;
                    }
                    case FLOAT -> {
                        castOpcode2D = F2D;
                        castOpcodeD2 = D2F;
                    }
                    default -> throw new IllegalArgumentException();
                }

                generateExpr(binary.expr1(), mv, varSignatures, requiredType);
                mv.visitInsn(castOpcode2D);

                generateExpr(binary.expr2(), mv, varSignatures, requiredType);
                mv.visitInsn(castOpcode2D);

                mv.visitMethodInsn(INVOKESTATIC, "java/lang/Math",
                        "pow", "(DD)D", false);
                mv.visitInsn(castOpcodeD2);

            }

            return;
        }

        generateExpr(binary.expr1(), mv, varSignatures, requiredType);
        generateExpr(binary.expr2(), mv, varSignatures, requiredType);

        int opcode = ASMStatics.getOpcodeForBinOperationForType(requiredType, binary.operator());

        mv.visitInsn(opcode);
    }

    private void generateExprVal(Expr expr, MethodVisitor mv, List<VarSignature> varSignatures, Decl.Type requiredType) {
        if (expr instanceof Expr.IntLiteral(long value, int line)) {
            if (requiredType == Decl.Type.INT || requiredType == Decl.Type.BYTE || requiredType == Decl.Type.SHORT) {
                int intValue = (int)value;

                int opcode = LDC;

                if (ASMStatics.intIsIconst(intValue)) {
                    opcode = intValue + 3;
                } else if (ASMStatics.intIsByte(intValue)) {
                    opcode = BIPUSH;
                } else if (ASMStatics.intIsShort(intValue)) {
                    opcode = SIPUSH;
                }

                if (opcode <= 8) {
                    mv.visitInsn(opcode);
                } else if (opcode == LDC) {
                    mv.visitLdcInsn(intValue);
                } else {
                    mv.visitIntInsn(opcode, intValue);
                }
            } else if (requiredType == Decl.Type.LONG) {
                if (value > -1 && value < 2) {
                    mv.visitInsn((int)value + 9);
                } else {
                    mv.visitLdcInsn(value);
                }
            }
        } else if (expr instanceof Expr.FloatLiteral(double value, int line)) {
            if (requiredType == Decl.Type.FLOAT) {
                float floatVal = (float)value;

                if (floatVal % 1 == 0 && floatVal > -1f && floatVal < 3f) {
                    mv.visitInsn((int)floatVal + 11);
                } else {
                    mv.visitLdcInsn(floatVal);
                }
            } else if (requiredType == Decl.Type.DOUBLE) {
                if (value % 1 == 0 && value > -1f && value < 2f) {
                    mv.visitInsn((int)value + 14);
                } else {
                    mv.visitLdcInsn(value);
                }
            }
        } else if (expr instanceof Expr.CharLiteral(char value, int line)) {
            int intValue = (int)value;

            int opcode = LDC;

            if (ASMStatics.intIsIconst(intValue)) {
                opcode = intValue + 3;
            } else if (ASMStatics.intIsByte(intValue)) {
                opcode = BIPUSH;
            } else if (ASMStatics.intIsShort(intValue)) {
                opcode = SIPUSH;
            }

            if (opcode <= 8) {
                mv.visitInsn(opcode);
            } else if (opcode == LDC) {
                mv.visitLdcInsn(intValue);
            } else {
                mv.visitIntInsn(opcode, intValue);
            }

        } else if (expr instanceof Expr.BoolLiteral(boolean value, int line)) {
            int intValue = value ? 1 : 0;

            int opcode = intValue + 3;
            mv.visitInsn(opcode);

        } else if (expr instanceof Expr.Variable(String name, int line)) {
            VarSignature varSignature = new VarSignature(name, requiredType);
            int index = varSignatures.indexOf(varSignature);

            int opcode = ASMStatics.getLoadOpcodeForType(varSignature.type());

            mv.visitVarInsn(opcode, index);
        } else if (expr instanceof Expr.CallExpr(String name, List<Expr> inputParams, int line)) {
            if (name.startsWith("__println")) {
                mv.visitFieldInsn(GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;");

                FunctionSignature functionSignature = null;
                for (FunctionSignature funcSig : programSemantics.functionSignatures()) {
                    if (name.equals(funcSig.name())) functionSignature = funcSig;
                }

                int i = 0;
                for (Expr param : inputParams) {
                    generateExpr(param, mv, varSignatures, functionSignature.inputParamTypes().get(i));
                    i++;
                }

                List<Type> parameterTypes = functionSignature.inputParamTypes().stream()
                        .map(ASMStatics::convertAstTypeToAsm).toList();
                String descriptor = Type.getMethodDescriptor(
                        ASMStatics.convertAstTypeToAsm(functionSignature.returnType()), parameterTypes.toArray(new Type[0])
                );

                mv.visitMethodInsn(
                        INVOKEVIRTUAL, "java/io/PrintStream", "println", descriptor, false
                );

                return;
            }

            FunctionSignature functionSignature = null;
            for (FunctionSignature funcSig : programSemantics.functionSignatures()) {
                if (name.equals(funcSig.name())) functionSignature = funcSig;
            }

            int i = 0;
            for (Expr param : inputParams) {
                Decl.Type paramType = functionSignature.inputParamTypes().get(i);

                generateExpr(param, mv, varSignatures, paramType);

                /*if (paramType == Decl.Type.CHAR) {
                    mv.visitInsn(I2C);
                } else if (paramType == Decl.Type.BYTE) {
                    mv.visitInsn(I2B);
                } else if (paramType == Decl.Type.SHORT) {
                    mv.visitInsn(I2S);
                } else */if (paramType == Decl.Type.BOOL) {
                    Label isFalse = new Label();
                    Label done = new Label();

                    mv.visitJumpInsn(IFEQ, isFalse);
                    mv.visitInsn(ICONST_1);
                    mv.visitJumpInsn(GOTO, done);

                    mv.visitLabel(isFalse);
                    mv.visitInsn(ICONST_0);

                    mv.visitLabel(done);
                }

                i++;
            }

            List<Type> parameterTypes = functionSignature.inputParamTypes().stream()
                    .map(ASMStatics::convertAstTypeToAsmForMethods)
                    .toList();
            String descriptor = Type.getMethodDescriptor(
                    ASMStatics.convertAstTypeToAsmForMethods(functionSignature.returnType()), parameterTypes.toArray(new Type[0])
            );

            mv.visitMethodInsn(
                    INVOKESTATIC, ast.classDecl().name(),
                    functionSignature.name(), descriptor, false
            );
        }
    }


    //privates
    private boolean isExprVal(Expr expr) {
        return expr instanceof Expr.IntLiteral
                || expr instanceof Expr.FloatLiteral
                || expr instanceof Expr.CharLiteral
                || expr instanceof Expr.BoolLiteral
                || expr instanceof Expr.Variable
                || expr instanceof Expr.CallExpr;
    }

    private void updateVar(MethodVisitor mv, Decl.Type type, Expr.BinaryOperator operator, int index,
                           Expr val, List<VarSignature> varSignatures) {
        int storeOpcode = ASMStatics.getStoreOpcodeForType(type);
        int loadOpcode = ASMStatics.getLoadOpcodeForType(type);

        mv.visitVarInsn(loadOpcode, index);
        generateExpr(val, mv, varSignatures, type);
        mv.visitInsn(ASMStatics.getOpcodeForBinOperationForType(type, operator));
        mv.visitVarInsn(storeOpcode, index);
    }

    private VarSignature getVarSigInVarSigList(List<VarSignature> varSignatures, String varName) {
        VarSignature varSignature = null;
        for (VarSignature varSig : varSignatures) {
            if (varSig != null && varName.equals(varSig.name())) {
                varSignature = varSig;
            }
        }
        return varSignature;
    }
}
