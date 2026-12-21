package com.redfox.gesha.semantic.domain;

import com.redfox.gesha.ast.Program;

import java.util.List;
import java.util.Map;

public record ProgramSemantics(Program program,
        List<FunctionSignature> functionSignatures, Map<String, List<VarSignature>> varSignatures,
                               Map<String, List<ExprSignature>> exprSignatures) {
}
