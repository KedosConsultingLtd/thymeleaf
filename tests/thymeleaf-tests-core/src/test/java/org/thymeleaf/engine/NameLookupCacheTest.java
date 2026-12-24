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
package org.thymeleaf.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public final class NameLookupCacheTest {


    @Test
    public void repositoryIsAskedOncePerExactName() {
        final AtomicInteger asked = new AtomicInteger();
        final NameLookupCache<String> cache = new NameLookupCache<>();
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals("class", cache.get("CLASS", n -> { asked.incrementAndGet(); return n.toLowerCase(); }));
            Assertions.assertEquals("th:if", cache.get("th", "if", (p, n) -> { asked.incrementAndGet(); return p + ":" + n; }));
        }
        Assertions.assertEquals(2, asked.get());
    }


    @Test
    public void prefixesAndCompleteNamesAreKeptApart() {
        final NameLookupCache<String> cache = new NameLookupCache<>();
        Assertions.assertEquals("complete", cache.get("text", n -> "complete"));
        Assertions.assertEquals("th", cache.get("th", "text", (p, n) -> p));
        Assertions.assertEquals("sec", cache.get("sec", "text", (p, n) -> p));
        Assertions.assertEquals("none", cache.get(null, "text", (p, n) -> "none"));
        Assertions.assertEquals("complete", cache.get("text", n -> "other"));
    }


    @Test
    public void namesOverTheLimitStillResolve() {
        final AtomicInteger asked = new AtomicInteger();
        final NameLookupCache<String> cache = new NameLookupCache<>(2);
        for (int round = 0; round < 2; round++) {
            for (final String name : new String[] { "a", "b", "c" }) {
                Assertions.assertEquals(name, cache.get(name, n -> { asked.incrementAndGet(); return n; }));
            }
        }
        Assertions.assertEquals(4, asked.get()); // a and b once, c every time
    }


    @Test
    public void limitCoversEveryPrefixAndLongOrNonAsciiNamesAreNotKept() {
        final NameLookupCache<String> cache = new NameLookupCache<>(10);
        for (int i = 0; i < 500; i++) {
            cache.get("name" + i, n -> n);
            cache.get("prefix" + i, "name" + i, (p, n) -> n);
        }
        Assertions.assertEquals(10, cache.size());

        final NameLookupCache<String> empty = new NameLookupCache<>();
        final String longName = String.join("", java.util.Collections.nCopies(200, "x"));
        Assertions.assertEquals(longName, empty.get(longName, n -> n));
        Assertions.assertEquals(longName, empty.get("th", longName, (p, n) -> n));
        Assertions.assertEquals("a", empty.get(longName, "a", (p, n) -> n));
        Assertions.assertEquals("cl\u0131ck", empty.get("cl\u0131ck", n -> n));
        Assertions.assertEquals("a", empty.get("\u017Fec", "a", (p, n) -> n));
        Assertions.assertEquals(0, empty.size());
    }


    @Test
    public void limitHoldsWhenManyThreadsFillIt() throws Exception {
        final NameLookupCache<String> cache = new NameLookupCache<>(100);
        final ExecutorService threads = Executors.newFixedThreadPool(8);
        try {
            final List<Future<?>> done = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                done.add(threads.submit(() -> {
                    for (int i = 0; i < 2000; i++) {
                        Assertions.assertEquals("n" + i, cache.get("n" + i, n -> n));
                        Assertions.assertTrue(cache.size() <= 108); // each thread may count one before giving it back
                    }
                }));
            }
            for (final Future<?> d : done) {
                d.get();
            }
        } finally {
            threads.shutdownNow();
        }
        Assertions.assertTrue(cache.size() <= 100);
    }


    @Test
    public void namesStaySingletonsWhateverTheSpellingOrTheThread() throws Exception {
        final ExecutorService threads = Executors.newFixedThreadPool(8);
        try {
            for (int i = 0; i < 200; i++) {
                final String name = "data-lookup-" + i;
                final List<Future<AttributeName>> found = new ArrayList<>();
                for (int t = 0; t < 8; t++) {
                    final String spelling = (t % 2 == 0 ? name : name.toUpperCase());
                    found.add(threads.submit(() -> AttributeNames.forHTMLName(spelling)));
                }
                // Attribute names are compared with ==, so every lookup has to give the same object
                final AttributeName expected = AttributeNames.forHTMLName(name);
                for (final Future<AttributeName> attributeName : found) {
                    Assertions.assertSame(expected, attributeName.get());
                }
                Assertions.assertSame(AttributeNames.forHTMLName("th", name), AttributeNames.forHTMLName("TH:" + name));
                Assertions.assertSame(ElementNames.forHTMLName(name), ElementNames.forHTMLName(name.toUpperCase()));
            }
        } finally {
            threads.shutdownNow();
        }
    }

}
