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

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * <p>
 *   Lock-free exact-match front for the element/attribute name and definition repositories.
 * </p>
 * <p>
 *   The repositories find a name with a (case-insensitive, in HTML) binary search under a shared read lock, and
 *   are asked for the same few names many times in every render. This remembers the answer for the exact strings
 *   asked for. It is safe because repositories only ever grow: the object registered for a name never changes.
 * </p>
 * <p>
 *   Names can come from data (markup parsed at run time), so what it holds is limited: a fixed number of names in
 *   all, with or without prefix, none of them long. Only plain ASCII names are kept: case-insensitive order is not
 *   well defined for some others, so the repository may not always answer the same for them. Any other name is simply looked up in the repository.
 * </p>
 *
 * @since 3.1.7.KEDOS-3
 */
final class NameLookupCache<T> {

    static final int MAX_ENTRIES = 4096;
    static final int MAX_PREFIXES = 64;
    static final int MAX_NAME_LENGTH = 128;

    private final int maxEntries;
    private final AtomicInteger entryCount = new AtomicInteger();
    private final ConcurrentMap<String, T> byCompleteName = new ConcurrentHashMap<>(256);
    private final ConcurrentMap<String, ConcurrentMap<String, T>> byPrefixAndName = new ConcurrentHashMap<>(8);


    NameLookupCache() {
        this(MAX_ENTRIES);
    }


    NameLookupCache(final int maxEntries) {
        super();
        this.maxEntries = maxEntries;
    }


    T get(final String completeName, final Function<String, T> repository) {
        final T cached = this.byCompleteName.get(completeName);
        return cached != null ? cached : remember(this.byCompleteName, completeName, repository.apply(completeName));
    }


    T get(final String prefix, final String name, final BiFunction<String, String, T> repository) {
        if (prefix == null || name == null) {
            return repository.apply(prefix, name);
        }
        ConcurrentMap<String, T> byName = this.byPrefixAndName.get(prefix);
        if (byName != null) {
            final T cached = byName.get(name);
            if (cached != null) {
                return cached;
            }
        } else if (!isRememberable(prefix) || this.byPrefixAndName.size() >= MAX_PREFIXES) {
            return repository.apply(prefix, name);
        } else {
            byName = this.byPrefixAndName.computeIfAbsent(prefix, p -> new ConcurrentHashMap<>());
        }
        return remember(byName, name, repository.apply(prefix, name));
    }


    int size() {
        return this.entryCount.get();
    }


    private T remember(final ConcurrentMap<String, T> entries, final String name, final T value) {
        if (value == null || !isRememberable(name) || this.entryCount.get() >= this.maxEntries) {
            return value;
        }
        if (this.entryCount.incrementAndGet() > this.maxEntries || entries.putIfAbsent(name, value) != null) {
            this.entryCount.decrementAndGet(); // no room left, or another thread has just added it
        }
        return value;
    }


    private static boolean isRememberable(final String name) {
        if (name.length() > MAX_NAME_LENGTH) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            if (name.charAt(i) > 127) {
                return false;
            }
        }
        return true;
    }

}
