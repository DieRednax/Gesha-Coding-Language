package com.redfox.gesha.semantic.domain;

import com.redfox.gesha.ast.Decl;

public record VarSignature(String name, Decl.Type type) {
}
