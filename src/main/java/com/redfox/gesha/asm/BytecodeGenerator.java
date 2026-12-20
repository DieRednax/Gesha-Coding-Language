package com.redfox.gesha.asm;

import com.redfox.gesha.asm.statics.ASMStatics;
import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;
import com.redfox.gesha.ast.Program;
import com.redfox.gesha.ast.Stmt;
import com.redfox.gesha.semantic.domain.FunctionSignature;
import com.redfox.gesha.semantic.domain.ProgramSemantics;
import com.redfox.gesha.semantic.domain.VarSignature;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

import java.util.List;

import static org.objectweb.asm.Opcodes.*;

public class BytecodeGenerator {
    private final ProgramSemantics programSemantics;
    private final Program ast;
    private final ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);

    public BytecodeGenerator(ProgramSemantics programSemantics) {
        this.programSemantics = programSemantics;
        this.ast = programSemantics.program();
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
                ASMStatics.convertAstTypeToAsm(functionParam.type())
        ).toList();
        String descriptor = Type.getMethodDescriptor(
                ASMStatics.convertAstTypeToAsm(functionDecl.type()), parameterTypes.toArray(new Type[0])
        );

        Label start = new Label();
        Label end = new Label();

        MethodVisitor mv = cw.visitMethod(
            accScope | acc,
                functionDecl.name(),
                descriptor,
                null,
                null
        );


        mv.visitCode();
        mv.visitLabel(start);

//        mv.visitInsn(ICONST_5);
//        mv.visitVarInsn(ISTORE, 0);

        for (Stmt stmt : functionDecl.stmts()) {
            generateStmt(stmt, mv, varSignatures, functionDecl);
        }

        mv.visitLabel(end);

        for (VarSignature varSignature : varSignatures) {
            mv.visitLocalVariable(
                    varSignature.name(),
                    ASMStatics.convertAstTypeToAsm(varSignature.type()).getDescriptor(),
                    null,
                    start, end,
                    varSignatures.indexOf(new VarSignature(varSignature.name(), varSignature.type()))
            );
        }

        mv.visitMaxs(0, 0);
        mv.visitEnd();

    }

    private void generateStmt(Stmt stmt, MethodVisitor mv, List<VarSignature> varSignatures, Decl.FunctionDecl functionDecl) {
        if (stmt instanceof Stmt.ReturnStmt(Expr expr, int line)) {
            if (expr == null) {
                mv.visitInsn(RETURN);
            } else {
                generateExpr(expr, mv, varSignatures, functionDecl.type());
                switch (functionDecl.type()) {
                    case INT -> mv.visitInsn(IRETURN);
                    case LONG -> mv.visitInsn(LRETURN);
                    case FLOAT -> mv.visitInsn(FRETURN);
                    case DOUBLE -> mv.visitInsn(DRETURN);
                }
            }
        } else if (stmt instanceof Stmt.VarDeclStmt(Decl.VariableDecl decl, int line)) {
            generateVarDecl(decl, mv, varSignatures);
        }
//        else if (stmt instanceof Stmt.ExprStmt(Expr expr, int line)) {
//            generateExpr(expr, mv, varSignatures, Decl.Type.VOID);
//        }
    }

    private void generateVarDecl(Decl.VariableDecl varDecl, MethodVisitor mv, List<VarSignature> varSignatures) {
        generateExpr(varDecl.init(), mv, varSignatures, varDecl.type());

        int opcode = switch (varDecl.type()) {
            case INT -> ISTORE;
            case LONG -> LSTORE;
            case FLOAT -> FSTORE;
            case DOUBLE -> DSTORE;
            default -> ASTORE;
        };

        mv.visitVarInsn(opcode, varSignatures.indexOf(new VarSignature(varDecl.name(), varDecl.type())));
    }

    private void generateExpr(Expr expr, MethodVisitor mv, List<VarSignature> varSignatures, Decl.Type requiredType) {
        generateExprVal(expr, mv, varSignatures, requiredType);
    }


    private void generateExprVal(Expr expr, MethodVisitor mv, List<VarSignature> varSignatures, Decl.Type requiredType) {
        if (expr instanceof Expr.IntLiteral(long value, int line)) {
            if (requiredType == Decl.Type.INT) {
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
        } else if (expr instanceof Expr.Variable(String name, int line)) {
            VarSignature varSignature = new VarSignature(name, requiredType);
            int index = varSignatures.indexOf(varSignature);

            int opcode = switch (varSignature.type()) {
                case INT -> ILOAD;
                case FLOAT -> FLOAD;
                case LONG -> LLOAD;
                case DOUBLE -> DLOAD;
                default -> ALOAD;
            };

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

                mv.visitMethodInsn(
                        INVOKEVIRTUAL, "java/io/PrintStream", "println", "(I)V", false
                );

                return;
            }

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
                    INVOKESTATIC, ast.classDecl().name(),
                    functionSignature.name(), descriptor, false
            );
        }
    }
}
