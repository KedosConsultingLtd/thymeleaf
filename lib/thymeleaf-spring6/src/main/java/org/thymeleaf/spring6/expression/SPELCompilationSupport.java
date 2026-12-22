/*
 * =============================================================================
 *
 *   Copyright (c) 2026 Kedos Consulting Limited
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 * =============================================================================
 */
package org.thymeleaf.spring6.expression;

import org.springframework.expression.spel.SpelNode;
import org.springframework.expression.spel.ast.OpDec;
import org.springframework.expression.spel.ast.OpDivide;
import org.springframework.expression.spel.ast.OpInc;
import org.springframework.expression.spel.ast.OpMinus;
import org.springframework.expression.spel.ast.OpModulus;
import org.springframework.expression.spel.ast.OpMultiply;
import org.springframework.expression.spel.ast.OpPlus;
import org.springframework.expression.spel.ast.StringLiteral;

/**
 * Decides whether a Spring EL expression can be compiled without risking a different result.
 * <p>
 *   Spring compiles arithmetic for the number types of the evaluation that triggered compilation, and converts later
 *   operands to those types without failing: {@code x + 1} compiled when {@code x} was an {@code Integer} returns
 *   {@code 4} for {@code 3.5}. No exception is thrown, so {@code SpelCompilerMode.MIXED} does not fall back to
 *   interpretation. Expressions doing arithmetic are therefore always interpreted. String concatenation is
 *   recognised by one of its operands being a literal, and can be compiled.
 * </p>
 */
final class SPELCompilationSupport {

    private SPELCompilationSupport() {
        super();
    }

    static boolean isSafeToCompile(final SpelNode node) {
        if (isNumericOnly(node) || (node instanceof OpPlus && !isStringConcatenation(node))) {
            return false;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (!isSafeToCompile(node.getChild(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isNumericOnly(final SpelNode node) {
        return node instanceof OpMinus || node instanceof OpMultiply || node instanceof OpDivide
                || node instanceof OpModulus || node instanceof OpInc || node instanceof OpDec;
    }

    private static boolean isStringConcatenation(final SpelNode node) {
        if (node instanceof StringLiteral) {
            return true;
        }
        if (!(node instanceof OpPlus)) {
            return false;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (isStringConcatenation(node.getChild(i))) {
                return true;
            }
        }
        return false;
    }

}
