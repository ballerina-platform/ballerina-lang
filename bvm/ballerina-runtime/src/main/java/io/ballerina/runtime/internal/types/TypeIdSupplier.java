/*
 *  Copyright (c) 2025, WSO2 LLC. (http://www.wso2.com).
 *
 *  WSO2 LLC. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package io.ballerina.runtime.internal.types;

import io.ballerina.runtime.api.types.TypeIdentifier;
import io.ballerina.runtime.internal.types.semtype.CacheFactory;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Use to get a unique id for a type. Multiple instances of the same type (Based on the {@code TypeIdentifier}) will get
 * the same id. Type Ids should be preferred over comparing instances (and {@code TypeIdentifier}s) directly, for caches
 * and equals.
 *
 * @since 2201.12.0
 */
public final class TypeIdSupplier {

    // Anydata         : 2
    // JSON            : 2
    // XML             : 9
    // Immutable types : 10
    // Reserved Base   = 23 (total above)
    // Total Reserved  = 23 * (1 + 2 + 2) = 115 (2 for map and arrays per each)
    public static final int MAX_RESERVED_ID = 128;
    private static final Map<TypeIdentifier, Long> cache = CacheFactory.createCachingHashMap();
    private static final AtomicLong nextNamedId = new AtomicLong(MAX_RESERVED_ID);
    private static final AtomicLong nextReservedId = new AtomicLong(0);
    // Anonymous types can be created on each execution of an expression (e.g. typeof), so unlike other ids the
    // number of anonymous ids grows with the work done by the program. This is why ids are long: an
    // int counter runs out in ~11 hours when using 54,000 ids per second, whereas the
    // 2^63 ids we have here will last ~5.4 million years at the same rate (~292 years even at a billion ids per
    // second). Counter starts again when the JVM restarts, so we don't expect to ever exhaust it.
    private static final AtomicLong nextAnonId = new AtomicLong(-2);
    private static final AtomicBoolean reservedIdsExhausted = new AtomicBoolean(false);

    private TypeIdSupplier() {

    }

    public static long namedId(TypeIdentifier id) {
        if (id.avoidCaching()) {
            return getAnonId();
        }
        var cachedId = cache.get(id);
        if (cachedId != null) {
            return cachedId;
        }
        var newId = getNamedId();
        cache.put(id, newId);
        return newId;
    }

    public static long getReservedId() {
        // This can happen if there are a lot of maps and arrays with reserved ids (T[][][][]). In that case we will
        // gracefully overflow to named ids.
        if (reservedIdsExhausted.get()) {
            return getNamedId();
        }
        long id = nextReservedId.getAndIncrement();
        if (id >= MAX_RESERVED_ID) {
            reservedIdsExhausted.set(true);
            return getNamedId();
        }
        return id;
    }

    public static long getNamedId() {
        long id = nextNamedId.getAndIncrement();
        // Non-negative ids must always fit in an int, since they can be used as array indices.
        if (id > Integer.MAX_VALUE) {
            throw new IllegalStateException("Named type ids exhausted");
        }
        return id;
    }

    public static long getAnonId() {
        long id = nextAnonId.getAndDecrement();
        // If the counter wraps around, ids become positive and will be treated as named ids.
        if (!isAnon(id)) {
            throw new IllegalStateException("Anonymous type ids exhausted");
        }
        return id;
    }

    public static IdKind kind(long id) {
        if (id < 0) {
            return IdKind.UNNAMED;
        }
        if (id < MAX_RESERVED_ID) {
            return IdKind.RESERVED;
        }
        return IdKind.NAMED;
    }

    public enum IdKind {
        RESERVED,
        NAMED,
        UNNAMED
    }

    public static boolean isAnon(long id) {
        return id < 0;
    }
}
