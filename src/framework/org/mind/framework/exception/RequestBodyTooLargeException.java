package org.mind.framework.exception;

/**
 * @author marcus
 * @version 1.0
 * @date 2026/11/30
 */
public final class RequestBodyTooLargeException extends RuntimeException {

    public RequestBodyTooLargeException(int maxBytes) {
        super("Request body exceeds " + maxBytes + " bytes");
    }
}
