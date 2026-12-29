/*
 *  Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com).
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

package io.ballerina.runtime.test;

import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.values.BError;
import io.ballerina.runtime.api.values.BXmlItem;
import org.testng.Assert;
import org.testng.annotations.Test;

import javax.xml.namespace.QName;

/**
 * Test cases for cycle detection when setting the children of an xml element. An element remembers its
 * parents, and adding one of its parents (or their ancestors) as its child must fail.
 */
public class XmlCycleDetectionTests {

    private static final String XML_OPERATION_ERROR = "{ballerina/lang.xml}XMLOperationError";
    private static final String CYCLE_DETECTED = "Cycle detected";

    @Test
    public void testCycleWithOneParent() {
        BXmlItem parent = element("parent");
        BXmlItem child = element("child");
        parent.setChildren(child);
        assertCycleError(child, parent);
    }

    @Test
    public void testCycleWithManyParents() {
        BXmlItem child = element("child");
        BXmlItem[] parents = {element("parent1"), element("parent2"), element("parent3")};
        for (BXmlItem parent : parents) {
            parent.setChildren(child);
        }
        for (BXmlItem parent : parents) {
            assertCycleError(child, parent);
        }
    }

    @Test
    public void testCycleWithGrandparent() {
        BXmlItem grandparent = element("grandparent");
        BXmlItem parent = element("parent");
        BXmlItem child = element("child");
        grandparent.setChildren(parent);
        parent.setChildren(child);
        assertCycleError(child, grandparent);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void testNoCycleAfterOnlyParentRemovesChild() {
        BXmlItem parent = element("parent");
        BXmlItem child = element("child");
        parent.setChildren(child);
        parent.removeChildren("child");

        child.setChildren(parent);
        Assert.assertSame(child.getChildrenSeq().getChildrenList().get(0), parent);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void testCycleAfterOneOfManyParentsRemovesChild() {
        BXmlItem parent1 = element("parent1");
        BXmlItem parent2 = element("parent2");
        BXmlItem child = element("child");
        parent1.setChildren(child);
        parent2.setChildren(child);
        parent1.removeChildren("child");

        // parent1 is no longer a parent, so it can become a child.
        child.setChildren(parent1);
        Assert.assertSame(child.getChildrenSeq().getChildrenList().get(0), parent1);
        // parent2 is still a parent.
        assertCycleError(child, parent2);
    }

    private static BXmlItem element(String name) {
        return ValueCreator.createXmlItem(new QName(name), false);
    }

    private static void assertCycleError(BXmlItem element, BXmlItem newChild) {
        BError error = Assert.expectThrows(BError.class, () -> element.setChildren(newChild));
        Assert.assertEquals(error.getErrorMessage().getValue(), XML_OPERATION_ERROR);
        String details = error.getDetails().toString();
        Assert.assertTrue(details.contains(CYCLE_DETECTED), details);
    }
}
