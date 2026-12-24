/*
 * =============================================================================
 *
 *   Copyright (c) 2011-2026 Thymeleaf (http://www.thymeleaf.org)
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

import java.util.Collections;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.thymeleaf.IEngineConfiguration;
import org.thymeleaf.context.ExpressionContext;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.standard.expression.IStandardExpression;
import org.thymeleaf.standard.expression.StandardExpressionExecutionContext;
import org.thymeleaf.standard.expression.StandardExpressions;

/**
 * The check for restricted external access is done once per computed expression. An expression evaluated first where
 * external access is allowed must still be rejected, every time, where it is restricted.
 */
public class SPELExternalAccessCheckOnceTest {


    @ParameterizedTest
    @ValueSource(strings = {
            "new java.lang.Integer(3)", "T(java.lang.Math).max(1, 2)", "param.x", "T (java.lang.Math).PI", "x + new Integer(1)" })
    public void unrestrictedEvaluationDoesNotLiftTheRestriction(final String text) {
        final IEngineConfiguration configuration = configuration();
        final IStandardExpression expression = parse(configuration, text);
        for (int i = 0; i < 3; i++) {
            evaluateIgnoringFailures(configuration, expression, StandardExpressionExecutionContext.NORMAL);
            assertRejected(configuration, expression);
            // Another expression object with the same text shares the computed expression through the cache
            assertRejected(configuration, parse(configuration, text));
        }
    }


    @ParameterizedTest
    @ValueSource(strings = { "x", "x + 1", "'new ' + x", "'T(a) ' + x" })
    public void allowedExpressionsGiveTheSameResultInAnyOrder(final String text) {
        final IEngineConfiguration configuration = configuration();
        final IStandardExpression expression = parse(configuration, text);
        final Object expected =
                expression.execute(context(configuration), StandardExpressionExecutionContext.NORMAL);
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals(expected, expression.execute(
                    context(configuration), StandardExpressionExecutionContext.RESTRICTED_WITH_NORMAL_LINK_PARAMETERS));
            Assertions.assertEquals(expected, expression.execute(
                    context(configuration), StandardExpressionExecutionContext.RESTRICTED));
        }
    }


    private static void assertRejected(final IEngineConfiguration configuration, final IStandardExpression expression) {
        final TemplateProcessingException e = Assertions.assertThrows(TemplateProcessingException.class,
                () -> expression.execute(context(configuration), StandardExpressionExecutionContext.RESTRICTED));
        Assertions.assertTrue(e.getMessage().contains("is forbidden in this context"), e.getMessage());
    }

    private static void evaluateIgnoringFailures(
            final IEngineConfiguration configuration, final IStandardExpression expression,
            final StandardExpressionExecutionContext executionContext) {
        try {
            expression.execute(context(configuration), executionContext);
        } catch (final TemplateProcessingException ignored) {
            // Some are blocked by other rules too. What matters is that the expression has been computed and cached
        }
    }

    private static IEngineConfiguration configuration() {
        return new SpringTemplateEngine().getConfiguration();
    }

    private static IStandardExpression parse(final IEngineConfiguration configuration, final String text) {
        return StandardExpressions.getExpressionParser(configuration)
                .parseExpression(context(configuration), "${" + text + "}");
    }

    private static ExpressionContext context(final IEngineConfiguration configuration) {
        return new ExpressionContext(configuration, null, Collections.singletonMap("x", 3));
    }

}
