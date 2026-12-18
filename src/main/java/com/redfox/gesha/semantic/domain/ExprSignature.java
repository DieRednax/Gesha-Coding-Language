package com.redfox.gesha.semantic.domain;

import com.redfox.gesha.ast.Decl;
import com.redfox.gesha.ast.Expr;

public record ExprSignature(Decl.Type computeType, Expr expr) {
}
