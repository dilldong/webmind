package org.mind.framework.util;

import com.google.gson.JsonObject;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mind.framework.exception.BaseException;
import org.mind.framework.exception.RequestBodyTooLargeException;
import org.mind.framework.web.Action;
import org.mind.framework.web.dispatcher.handler.HandlerResult;
import org.mind.framework.web.server.WebServerConfig;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HttpUtilsTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void sharesBodyBetweenByteAndTextReaders(boolean bytesFirst) throws IOException {
        String text = "订单 café";
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        MockHttpServletRequest request = requestWithBody(bytes);

        if (bytesFirst) {
            assertArrayEquals(bytes, HttpUtils.getPostBytes(request));
        } else {
            assertEquals(text, HttpUtils.getPostString(request));
        }

        HttpUtils.getPostBytes(request)[0] = 0;
        assertEquals(text, HttpUtils.getPostString(request, false));
        assertEquals(text, HttpUtils.getPostString(new HttpServletRequestWrapper(request)));
        assertArrayEquals(bytes, HttpUtils.getPostBytes(request));
    }

    @Test
    void readsJsonWithUnknownLength() {
        String json = " {\"id\":1} ";
        HttpServletRequest request = unknownLength(requestWithBody(json.getBytes(StandardCharsets.UTF_8)));

        assertEquals(json, HttpUtils.getJson(request));
    }

    @Test
    void keepsEmptyBodyReturnValues() throws IOException {
        MockHttpServletRequest request = requestWithBody(new byte[0]);

        assertNull(HttpUtils.getPostBytes(request));
        assertEquals("", HttpUtils.getPostString(request));
        assertNull(HttpUtils.getJson(request));
    }

    @Test
    void clearsTheBodyCacheWithTheOtherRequestAttributes() throws IOException {
        MockHttpServletRequest request = requestWithBody(new byte[]{1});
        assertArrayEquals(new byte[]{1}, HttpUtils.getPostBytes(request));

        HttpUtils.clearRequestAttribute(request);
        request.setContent(new byte[]{2});

        assertArrayEquals(new byte[]{2}, HttpUtils.getPostBytes(request));
    }

    @Test
    void prechecksDeclaredLengthBeforeOpeningTheStream() {
        HttpServletRequest request = new HttpServletRequestWrapper(new MockHttpServletRequest("POST", "/orders")) {
            @Override
            public long getContentLengthLong() {
                return (long) WebServerConfig.INSTANCE.getMaxRequestBodySize() + 1;
            }

            @Override
            public ServletInputStream getInputStream() {
                throw new AssertionError("The stream should remain unopened");
            }
        };

        assertThrows(RequestBodyTooLargeException.class, () -> HttpUtils.getPostBytes(request));
    }

    @Test
    void limitsBytesReadWhenLengthIsUnknown() throws IOException {
        int limit = WebServerConfig.INSTANCE.getMaxRequestBodySize();
        byte[] bodyAtLimit = new byte[limit];
        HttpServletRequest accepted = unknownLength(requestWithBody(bodyAtLimit));
        HttpServletRequest rejected = unknownLength(requestWithBody(new byte[limit + 1]));

        assertArrayEquals(bodyAtLimit, HttpUtils.getPostBytes(accepted));
        assertThrows(RequestBodyTooLargeException.class, () -> HttpUtils.getPostString(rejected));
        assertThrows(RequestBodyTooLargeException.class, () -> HttpUtils.getPostBytes(rejected));
    }

    @Test
    void distinguishesIncompleteBodyFromEmptyBody() {
        HttpServletRequest request = new HttpServletRequestWrapper(requestWithBody(new byte[]{1})) {
            @Override
            public long getContentLengthLong() {
                return 2;
            }
        };

        assertThrows(EOFException.class, () -> HttpUtils.getPostBytes(request));
    }

    @Test
    void retainsTheReadFailureForActionAndDiagnostics() {
        IOException failure = new IOException("Request stream closed");
        MockHttpServletRequest original = requestWithBody(new byte[]{1});
        original.setContentType("application/json");
        HttpServletRequest unreadable = new HttpServletRequestWrapper(original) {
            private boolean opened;

            @Override
            public ServletInputStream getInputStream() throws IOException {
                assertFalse(opened);
                opened = true;
                throw failure;
            }
        };

        assertSame(failure, assertThrows(UncheckedIOException.class, () -> HttpUtils.getJson(unreadable)).getCause());
        assertSame(failure, assertThrows(IOException.class, () -> HttpUtils.getPostBytes(unreadable)));

        Action.setActionContext(unreadable, new MockHttpServletResponse());
        try {
            assertSame(failure, assertThrows(IOException.class, Action.getActionContext()::getPostString));
        } finally {
            Action.removeActionContext();
        }

        HandlerResult.setRequestAttribute(unreadable);
        JsonObject diagnostics = (JsonObject) unreadable.getAttribute(BaseException.EXCEPTION_REQUEST);
        assertEquals("POST", diagnostics.get(HandlerResult.REQUEST_METHOD).getAsString());
        assertFalse(diagnostics.has(HandlerResult.REQUEST_RAW_CONTENT));
    }

    @Test
    void acceptsJsonWhitespaceAndSupportsTypedActionReads() {
        String json = " \t{\"id\":1}\r\n";
        MockHttpServletRequest request = requestWithBody(json.getBytes(StandardCharsets.UTF_8));

        Action.setActionContext(request, new MockHttpServletResponse());
        try {
            Action action = Action.getActionContext();
            assertEquals(json, action.getJson());
            assertEquals(1, action.getJsonObject().get("id").getAsInt());
        } finally {
            Action.removeActionContext();
        }
    }

    @Test
    void acceptsAJsonArray() {
        String json = "\n [1,true] ";
        MockHttpServletRequest request = requestWithBody(json.getBytes(StandardCharsets.UTF_8));

        assertEquals(json, HttpUtils.getJson(request));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{id:1}", "{\"id\":1,}", "{} []", "5", "null"})
    void rejectsMalformedJsonAndKeepsTheObjectOrArrayContract(String json) {
        MockHttpServletRequest request = requestWithBody(json.getBytes(StandardCharsets.UTF_8));

        assertNull(HttpUtils.getJson(request));
    }

    @Test
    void takesTheClientAddressFromTheContainer() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.12");
        request.addHeader("X-Forwarded-For", "198.51.100.14");
        request.addHeader("X-Real-IP", "198.51.100.15");

        assertEquals("192.0.2.12", HttpUtils.getRequestIP(request));
        request.setRemoteAddr("2001:db8::12");
        assertEquals("2001:db8::12", HttpUtils.getRequestIP(request, false));
    }

    @Test
    void removesSessionParametersAndPreservesTheOtherPathSegments() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", "/store/catalog;jsessionid=session-one;color=red/item%20one/;jsessionid=session-two");
        request.setContextPath("/store");

        assertEquals("/catalog;color=red/item%20one", HttpUtils.getURI(request));
        request.setRequestURI("/store/catalog;jsessionidSuffix=value/item");
        assertEquals("/catalog;jsessionidSuffix=value/item", HttpUtils.getURI(request, false));
    }

    @Test
    void reconstructsTheUrlFromTheRequestAndRefreshesTheWholeCache() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/store/items/");
        request.setContextPath("/store");
        request.setServerName("orders.example");

        assertEquals("http://orders.example/store/items", HttpUtils.getURL(request));

        request.setRequestURI("/store/products");
        request.setScheme("https");
        request.setServerPort(8443);
        assertEquals("http://orders.example/store/items", HttpUtils.getURL(request));
        assertEquals("https://orders.example:8443/store/products", HttpUtils.getURL(request, false));
        assertEquals("/products", HttpUtils.getURI(request));
    }

    @Test
    void preservesUriDelimitersAndDecodesUtf8PercentEscapes() {
        String uri = "https://orders.example/café+中文😀?sort=asc#today";

        assertEquals(uri, HttpUtils.decodeURI(HttpUtils.encodeURI(uri)));
        assertEquals("/a%2Fb%3f?q=a%2Bb+c%23d%20", HttpUtils.decodeURI("/a%2Fb%3f?q=a%2Bb+c%23d%2520"));
        assertEquals("a b", HttpUtils.decodeURI("a%20b"));
        assertNull(HttpUtils.decodeURI(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"%", "%ZZ", "%C3", "%E4%BD", "%E2%28%A1"})
    void rejectsMalformedUriEscapes(String value) {
        assertThrows(IllegalArgumentException.class, () -> HttpUtils.decodeURI(value));
    }

    private static MockHttpServletRequest requestWithBody(byte[] bytes) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/orders");
        request.setContent(bytes);
        return request;
    }

    private static HttpServletRequest unknownLength(HttpServletRequest request) {
        return new HttpServletRequestWrapper(request) {
            @Override
            public int getContentLength() {
                return -1;
            }

            @Override
            public long getContentLengthLong() {
                return -1;
            }
        };
    }
}
