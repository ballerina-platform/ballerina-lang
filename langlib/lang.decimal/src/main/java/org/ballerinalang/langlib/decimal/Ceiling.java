/*
 * Copyright (c) 2019, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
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

package org.ballerinalang.langlib.decimal;

import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.values.BDecimal;

import java.math.RoundingMode;

/**
 * Native implementation of lang.decimal:ceiling(decimal).
 *
 * @since 1.0
 */
public class Ceiling {


    private Ceiling() {
    }
    public static BDecimal ceiling(BDecimal x) {
        if (x.value().scale() <= 0) {
            // Already an integer; expanding the exponent could exceed the 34-digit coefficient limit.
            return x;
        }
        return ValueCreator.createDecimalValue(x.value().setScale(0, RoundingMode.CEILING));
    }
}
