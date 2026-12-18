package com.redfox.gesha.semantic.domain;

import com.redfox.gesha.ast.Decl;

import java.util.List;

public record FunctionSignature(String name, Decl.Scope scope, List<Decl.Type> inputParamTypes, Decl.Type returnType) {
}
