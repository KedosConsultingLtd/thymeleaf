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

import java.math.BigDecimal;
import java.util.Collections;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.expression.spel.standard.SpelExpression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;

/**
 * Turning the SpEL compiler on must not change what a template prints. Spring compiles arithmetic for the number
 * types it saw first and silently converts later operands to them ({@code x + 1}, compiled for integers, gives 4 for
 * 3.5), so {@link SPELCompilationSupport} keeps arithmetic interpreted. The warm-up runs enough renders for
 * MIXED-mode compilation to happen.
 */
public class SPELCompiledArithmeticTest {

    private static final int WARM_UP_RENDERS = 200;

    private static final Object[] NUMBERS = {
            7, 7L, (short) 7, 3.5d, 2.25f, new BigDecimal("4.75"), new BigDecimal("12.10") };


    @ParameterizedTest
    @ValueSource(strings = {
            "x + 1", "x - 1", "x * 100", "x * 0.25", "x / 2", "x % 3", "-x", "x + x", "m['x'] * 100",
            "(m['x'] - 1) * 100", "'n' + (x + 1)", "x > 3 ? x + 1 : x", "x * 2 > x",
            "x > 3", "x == 7", "'n' + x", "x + 'n'", "'n' + x + x", "x", "m['x']" })
    public void compilerDoesNotChangeResultsWhenNumberTypesChange(final String expression) {
        final String template = "<p th:text=\"${" + expression + "}\"></p>";
        final SpringTemplateEngine interpreted = engine(false);
        for (final Object warmUpNumber : NUMBERS) {
            final SpringTemplateEngine compiled = engine(true);
            for (int i = 0; i < WARM_UP_RENDERS; i++) {
                render(compiled, template, warmUpNumber);
            }
            for (final Object number : NUMBERS) {
                Assertions.assertEquals(
                        render(interpreted, template, number), render(compiled, template, number),
                        () -> expression + " warmed up with " + describe(warmUpNumber) + ", then " + describe(number));
            }
        }
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "x", "x.name", "x['name']", "x?.name ?: 'none'", "x == 'a' ? 'b' : 'c'", "x > 3 and y < 2",
            "'a' + x", "x + 'a'", "'a' + x + y", "x + '-' + y", "#strings.isEmpty(x)" })
    public void expressionsWithoutArithmeticCanBeCompiled(final String expression) {
        Assertions.assertTrue(isSafeToCompile(expression));
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "x + 1", "x + y", "x - 1", "-x", "x * 2", "x / 2", "x % 2", "x++", "--x", "'a' + (x + y)",
            "x.price(y * 2)", "x[y + 1]", "x ? y - 1 : 0", "#numbers.formatDecimal(x / 20d, 1, 1)" })
    public void expressionsWithArithmeticAreNotCompiled(final String expression) {
        Assertions.assertFalse(isSafeToCompile(expression));
    }


    private static boolean isSafeToCompile(final String expression) {
        return SPELCompilationSupport.isSafeToCompile(
                ((SpelExpression) new SpelExpressionParser().parseExpression(expression)).getAST());
    }

    private static SpringTemplateEngine engine(final boolean compiler) {
        final SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(new StringTemplateResolver());
        engine.setEnableSpringELCompiler(compiler);
        return engine;
    }

    private static String render(final SpringTemplateEngine engine, final String template, final Object number) {
        final Context context = new Context();
        context.setVariable("x", number);
        context.setVariable("m", Collections.singletonMap("x", number));
        return engine.process(template, context);
    }

    private static String describe(final Object number) {
        return number.getClass().getSimpleName() + " " + number;
    }

}
