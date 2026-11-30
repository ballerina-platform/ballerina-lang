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

import io.ballerina.runtime.api.values.BXml;
import io.ballerina.runtime.api.values.BXmlItem;
import io.ballerina.runtime.internal.xml.XmlFactory;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.List;

import javax.xml.namespace.QName;

/**
 * Test cases for the element names created when parsing xml.
 */
public class XmlParserElementNameTests {

    @Test
    public void testElementsWithSameNameShareQName() {
        List<BXml> children = parseChildren("<root><item/><item/><other/></root>");
        QName firstItemName = getName(children.get(0));
        Assert.assertSame(getName(children.get(1)), firstItemName);
        Assert.assertEquals(getName(children.get(2)), new QName("other"));
    }

    @Test
    public void testPrefixIsKeptForSameNamespaceAndLocalName() {
        // QName.equals() ignores the prefix, so these elements have equal names with different prefixes.
        List<BXml> children = parseChildren(
                "<root xmlns:a=\"urn:x\" xmlns:b=\"urn:x\"><a:item/><b:item/><a:item/></root>");
        Assert.assertEquals(getName(children.get(0)).getPrefix(), "a");
        Assert.assertEquals(getName(children.get(1)).getPrefix(), "b");
        Assert.assertEquals(getName(children.get(2)).getPrefix(), "a");
        for (BXml child : children) {
            Assert.assertEquals(getName(child).getNamespaceURI(), "urn:x");
            Assert.assertEquals(getName(child).getLocalPart(), "item");
        }
    }

    private static List<BXml> parseChildren(String xml) {
        BXmlItem root = (BXmlItem) XmlFactory.parse(xml).getItem(0);
        return root.getChildrenSeq().getChildrenList();
    }

    private static QName getName(BXml element) {
        return ((BXmlItem) element).getQName();
    }
}
