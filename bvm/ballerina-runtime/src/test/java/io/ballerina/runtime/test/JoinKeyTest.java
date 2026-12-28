/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com)
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package io.ballerina.runtime.test;

import io.ballerina.runtime.api.creators.TypeCreator;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.types.PredefinedTypes;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.values.BArray;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.runtime.internal.query.utils.JoinKey;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.math.BigDecimal;

/**
 * Test cases for {@link JoinKey}.
 */
public class JoinKeyTest {

    @Test(dataProvider = "equalKeys")
    public void testEqualKeysHaveSameHashCode(Object lhs, Object rhs) {
        JoinKey lhsKey = new JoinKey(lhs);
        JoinKey rhsKey = new JoinKey(rhs);
        Assert.assertEquals(lhsKey.hashCode(), rhsKey.hashCode());
        Assert.assertEquals(lhsKey, rhsKey);
    }

    @DataProvider
    public Object[][] equalKeys() {
        BArray cyclicList = list(1L);
        cyclicList.append(cyclicList);
        // Equal to cyclicList, but it repeats [1, ...] twice before it refers back to itself.
        BArray unrolledCyclicList = list(1L);
        unrolledCyclicList.append(list(1L, unrolledCyclicList));

        BMap<BString, Object> cyclicMapping = map("a", 1L);
        cyclicMapping.put(str("self"), cyclicMapping);
        BMap<BString, Object> reorderedCyclicMapping = map();
        reorderedCyclicMapping.put(str("self"), reorderedCyclicMapping);
        reorderedCyclicMapping.put(str("a"), 1L);

        BArray shared = list(1L, 2L);
        return new Object[][]{
                {null, null},
                {1L, 1},
                {-0.0d, 0.0d},
                {Double.NaN, Double.NaN},
                {decimal("1.0"), decimal("1.00")},
                {map("a", 1L, "b", 2L), map("b", 2L, "a", 1L)},
                {list(shared, shared), list(list(1L, 2L), list(1L, 2L))},
                {nest(4, list(1L, null)), nest(4, list(1L, null))},
                {nest(10, map("a", list(-0.0d))), nest(10, map("a", list(0.0d)))},
                {cyclicList, unrolledCyclicList},
                {cyclicMapping, reorderedCyclicMapping}
        };
    }

    @Test(dataProvider = "deepKeysThatDiffer")
    public void testDeepKeysThatDifferHaveDifferentHashCodes(Object lhs, Object rhs) {
        JoinKey lhsKey = new JoinKey(lhs);
        JoinKey rhsKey = new JoinKey(rhs);
        Assert.assertNotEquals(lhsKey.hashCode(), rhsKey.hashCode());
        Assert.assertNotEquals(lhsKey, rhsKey);
    }

    @DataProvider
    public Object[][] deepKeysThatDiffer() {
        return new Object[][]{
                {nest(4, 1L), nest(4, 2L)},
                {nest(10, 1L), nest(10, 2L)},
                {deepMapping(1L), deepMapping(2L)},
                {nest(4, map("a", 1L)), nest(4, map("b", 1L))}
        };
    }

    // nest(4, 1) is [[[[1]]]].
    private static Object nest(int levels, Object innermost) {
        Object value = innermost;
        for (int i = 0; i < levels; i++) {
            value = list(value);
        }
        return value;
    }

    // deepMapping(1) is {a: {b: {c: {d: 1}}}}.
    private static Object deepMapping(Object innermost) {
        return map("a", map("b", map("c", map("d", innermost))));
    }

    private static BArray list(Object... members) {
        BArray list = ValueCreator.createArrayValue(TypeCreator.createArrayType(PredefinedTypes.TYPE_ANYDATA));
        for (Object member : members) {
            list.append(member);
        }
        return list;
    }

    private static BMap<BString, Object> map(Object... keysAndValues) {
        BMap<BString, Object> mapping =
                ValueCreator.createMapValue(TypeCreator.createMapType(PredefinedTypes.TYPE_ANYDATA));
        for (int i = 0; i < keysAndValues.length; i += 2) {
            mapping.put(str((String) keysAndValues[i]), keysAndValues[i + 1]);
        }
        return mapping;
    }

    private static BString str(String value) {
        return StringUtils.fromString(value);
    }

    private static Object decimal(String value) {
        return ValueCreator.createDecimalValue(new BigDecimal(value));
    }
}
