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
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.values.BError;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.runtime.api.values.BXml;
import io.ballerina.runtime.api.values.BXmlItem;
import io.ballerina.runtime.internal.TypeChecker;
import io.ballerina.runtime.internal.values.XmlItem;
import io.ballerina.runtime.internal.xml.XmlFactory;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.xml.namespace.QName;

/**
 * Test cases for the attribute map of an xml element. The attribute map is created only when it is needed.
 */
public class XmlAttributeMapTests {

    private static final BString ID = StringUtils.fromString("id");
    private static final BString VALUE = StringUtils.fromString("1");

    @Test
    public void testParserCreatesMapOnlyForElementsWithAttributes() {
        XmlItem root = parse("<root><a/><b id=\"1\"/></root>");
        assertNoMap(root);
        assertNoMap(child(root, 0));
        XmlItem b = child(root, 1);
        Assert.assertEquals(b.readAttributes().size(), 1);
        Assert.assertEquals(b.readAttributes().get(ID), VALUE);
    }

    @Test
    public void testParserKeepsNamespacesInMap() {
        XmlItem root = parse("<p:a xmlns:p=\"urn:p\"><p:b/><c xmlns=\"urn:c\"><d/></c></p:a>");
        BString prefixP = StringUtils.fromString(BXmlItem.XMLNS_NS_URI_PREFIX + "p");
        BString uriP = StringUtils.fromString("urn:p");
        BString uriC = StringUtils.fromString("urn:c");
        Assert.assertEquals(root.readAttributes().get(prefixP), uriP);
        // <b> has no namespace declaration, but it uses the prefix p.
        Assert.assertEquals(child(root, 0).readAttributes().get(prefixP), uriP);
        XmlItem c = child(root, 1);
        Assert.assertEquals(c.readAttributes().get(BXml.XMLNS_PREFIX), uriC);
        // <d> has no namespace declaration, but it is in the default namespace of <c>.
        Assert.assertEquals(child(c, 0).readAttributes().get(BXml.XMLNS_PREFIX), uriC);
    }

    @Test
    public void testWritingXmlDoesNotCreateMap() {
        String xml = "<root><a/><b id=\"1\"/></root>";
        XmlItem root = parse(xml);
        Assert.assertEquals(root.toString(), xml);
        assertNoMap(root);
        assertNoMap(child(root, 0));
    }

    @Test
    public void testReadingAttributeDoesNotCreateMap() {
        XmlItem element = parse("<a/>");
        Assert.assertNull(element.getAttribute("id", null));
        assertNoMap(element);
    }

    @Test
    public void testRemovingAttributeDoesNotCreateMap() {
        XmlItem element = parse("<a/>");
        element.removeAttribute("id");
        assertNoMap(element);
    }

    @Test
    public void testAttributesMapIsTheMapOfTheElement() {
        XmlItem element = parse("<a/>");
        BMap<BString, BString> attributes = element.getAttributesMap();
        Assert.assertSame(element.getAttributesMap(), attributes);

        // A change to the returned map changes the element.
        attributes.put(ID, VALUE);
        Assert.assertEquals(element.toString(), "<a id=\"1\"/>");
        Assert.assertEquals(element.getAttribute("id", null), VALUE);
    }

    @Test
    public void testReadonlyElementGetsFrozenMap() {
        BXmlItem element = ValueCreator.createXmlItem(new QName("a"), true);
        assertFrozenMap(element);
    }

    @Test
    public void testFrozenElementGetsFrozenMap() {
        XmlItem element = parse("<a/>");
        element.freezeDirect();
        assertNoMap(element);
        assertFrozenMap(element);
    }

    @Test
    public void testElementWithoutMapEqualsElementWithEmptyMap() {
        XmlItem withoutMap = parse("<a/>");
        XmlItem withEmptyMap = parse("<a/>");
        withEmptyMap.getAttributesMap();
        Assert.assertTrue(TypeChecker.isEqual(withoutMap, withEmptyMap));
        Assert.assertTrue(TypeChecker.isEqual(withEmptyMap, withoutMap));

        XmlItem withAttribute = parse("<a id=\"1\"/>");
        Assert.assertFalse(TypeChecker.isEqual(withoutMap, withAttribute));
        Assert.assertFalse(TypeChecker.isEqual(withAttribute, withoutMap));
        assertNoMap(withoutMap);
    }

    @Test
    public void testCopy() {
        XmlItem withoutMap = parse("<a/>");
        XmlItem copy = (XmlItem) withoutMap.copy(new HashMap<>());
        Assert.assertEquals(copy.toString(), "<a/>");
        assertNoMap(copy);

        // The copy has its own attribute map.
        XmlItem withAttribute = parse("<a id=\"1\"/>");
        XmlItem attributeCopy = (XmlItem) withAttribute.copy(new HashMap<>());
        attributeCopy.getAttributesMap().put(StringUtils.fromString("x"), VALUE);
        Assert.assertEquals(attributeCopy.toString(), "<a id=\"1\" x=\"1\"/>");
        Assert.assertEquals(withAttribute.toString(), "<a id=\"1\"/>");
    }

    @Test
    public void testHashCodeDoesNotChangeWhenMapIsCreated() {
        XmlItem element = parse("<a/>");
        int hashCode = element.hashCode();
        element.getAttributesMap();
        Assert.assertEquals(element.hashCode(), hashCode);
    }

    @Test
    public void testThreadsGetTheSameMapOfReadonlyElement() throws Exception {
        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        try {
            for (int i = 0; i < 200; i++) {
                BXmlItem element = ValueCreator.createXmlItem(new QName("a"), true);
                // All threads wait for this latch, so that they ask for the map at the same time.
                CountDownLatch start = new CountDownLatch(1);
                List<Future<BMap<BString, BString>>> results = new ArrayList<>();
                for (int j = 0; j < threadCount; j++) {
                    results.add(executor.submit(() -> {
                        start.await();
                        return element.getAttributesMap();
                    }));
                }
                start.countDown();
                BMap<BString, BString> firstMap = results.get(0).get();
                for (Future<BMap<BString, BString>> result : results) {
                    Assert.assertSame(result.get(), firstMap);
                }
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private static XmlItem parse(String xml) {
        return (XmlItem) XmlFactory.parse(xml).getItem(0);
    }

    private static XmlItem child(XmlItem element, int index) {
        return (XmlItem) element.getChildrenSeq().getChildrenList().get(index);
    }

    private static void assertNoMap(XmlItem element) {
        // readAttributes() returns the shared empty map when the element has no attribute map.
        Assert.assertSame(element.readAttributes(), Collections.emptyMap());
    }

    private static void assertFrozenMap(BXmlItem element) {
        BMap<BString, BString> attributes = element.getAttributesMap();
        Assert.assertTrue(attributes.isFrozen());
        Assert.expectThrows(BError.class, () -> attributes.put(ID, VALUE));
    }
}
