package org.mind.framework.util;

import org.apache.commons.io.IOUtils;
import org.bouncycastle.util.Strings;
import org.mind.framework.exception.RequestBodyTooLargeException;
import org.mind.framework.web.server.WebServerConfig;

import javax.servlet.ServletRequest;
import javax.servlet.ServletRequestWrapper;
import javax.servlet.http.HttpServletRequest;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

/**
 * @author marcus
 * @version 1.0
 * @date 2026/11/30
 */
final class RequestBody {
    private static final String ATTRIBUTE = RequestBody.class.getName();

    private byte[] bytes;
    private String text;
    private Exception readFailure;

    static RequestBody forRequest(HttpServletRequest request) {
        ServletRequest original = request;
        while (original instanceof ServletRequestWrapper) {
            original = ((ServletRequestWrapper) original).getRequest();
        }

        synchronized (original) {
            Object attribute = original.getAttribute(ATTRIBUTE);
            if (attribute instanceof RequestBody)
                return (RequestBody) attribute;

            RequestBody body = new RequestBody();
            request.setAttribute(ATTRIBUTE, body);
            return body;
        }
    }

    static void clear(HttpServletRequest request) {
        request.removeAttribute(ATTRIBUTE);
    }

    byte[] copyBytes(HttpServletRequest request) throws IOException {
        byte[] content = readBytes(request);
        return content.length == 0 ? null : content.clone();
    }

    synchronized String readText(HttpServletRequest request, boolean useCachedText) throws IOException {
        if (text == null || !useCachedText)
            text = Strings.fromUTF8ByteArray(readBytes(request));

        return text;
    }

    private synchronized byte[] readBytes(HttpServletRequest request) throws IOException {
        if (bytes != null)
            return bytes;

        if (readFailure instanceof IOException)
            throw (IOException) readFailure;

        if (readFailure instanceof RuntimeException)
            throw (RuntimeException) readFailure;

        try {
            bytes = readContent(request, WebServerConfig.INSTANCE.getMaxRequestBodySize());
            return bytes;
        } catch (IOException | RuntimeException failure) {
            readFailure = failure;
            throw failure;
        }
    }

    private static byte[] readContent(HttpServletRequest request, int maxBytes) throws IOException {
        long declaredLength = request.getContentLengthLong();
        if (declaredLength > maxBytes)
            throw new RequestBodyTooLargeException(maxBytes);

        if (declaredLength == 0)
            return new byte[0];

        InputStream input = request.getInputStream();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        IOUtils.copyLarge(input, buffer, 0L, maxBytes);
        byte[] content = buffer.toByteArray();

        if (content.length == maxBytes && input.read() != -1) {
            throw new RequestBodyTooLargeException(maxBytes);
        }

        if (content.length < declaredLength)
            throw new EOFException("Request body ended before its declared length");

        return content;
    }
}
