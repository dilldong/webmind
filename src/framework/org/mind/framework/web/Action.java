package org.mind.framework.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.mind.framework.exception.ThrowProvider;
import org.mind.framework.util.HttpUtils;
import org.mind.framework.util.JsonUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.UnsupportedEncodingException;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Enumeration;
import java.util.Objects;

/**
 * Holds all Servlet objects in ThreadLocal.
 *
 * @author dp
 */
public final class Action {
    private static final ThreadLocal<Action> ACTION_THREAD_LOCAL = new ThreadLocal<>();

    private final ServletContext context;
    private final HttpServletRequest request;
    private final HttpServletResponse response;

    private Action(HttpServletRequest request, HttpServletResponse response) {
        this.context = request.getServletContext();
        this.request = request;
        this.response = response;
    }

    public String getRemoteIp(boolean... forAttr) {
        return HttpUtils.getRequestIP(getRequest(), forAttr);
    }

    /**
     * Return the ServletContext of current web application.
     */
    public ServletContext getServletContext() {
        return context;
    }

    /**
     * Return current request object.
     */
    public HttpServletRequest getRequest() {
        return request;
    }

    public String encodeURIComponent(String value) {
        try {
            return HttpUtils.encodeURIComponent(value);
        } catch (UnsupportedEncodingException e) {
            ThrowProvider.doThrow(e);
            return null;
        }
    }

    public String encodeURI(String value) {
        try {
            return HttpUtils.encodeURI(value);
        } catch (UnsupportedEncodingException e) {
            ThrowProvider.doThrow(e);
            return null;
        }
    }

    public String decodeURI(String value) {
        try {
            return HttpUtils.decodeURI(value);
        } catch (UnsupportedEncodingException e) {
            ThrowProvider.doThrow(e);
            return null;
        }
    }

    public MultipartFile getFirstFile(String... keys) {
        MultiValueMap<String, MultipartFile> filesMap = getMultiValueMap();
        if (Objects.isNull(filesMap) || filesMap.isEmpty())
            return null;

        if (ArrayUtils.isEmpty(keys)) {
            String key = filesMap.containsKey("file[0]") ? "file[0]" : "file";
            return filesMap.getFirst(key);
        }

        return filesMap.getFirst(keys[0]);
    }

    public MultiValueMap<String, MultipartFile> getMultiValueMap() {
        if (isMultipartRequest())
            return ((MultipartHttpServletRequest) getRequest()).getMultiFileMap();

        return null;
    }

    public void setAttribute(String name, Object value) {
        getRequest().setAttribute(name, value);
    }

    public <T> T getAttribute(String name) {
        return getAttribute(name, null);
    }

    public <T> T getAttribute(String name, T defaultValue) {
        Object value = getRequest().getAttribute(name);
        if (Objects.isNull(value))
            return defaultValue;

        return (T) value;
    }

    public void removeAttribute(String name) {
        getRequest().removeAttribute(name);
    }

    /**
     * check current request
     */
    public boolean isMultipartRequest() {
        return HttpUtils.isMultipartRequest(getRequest());
    }

    /**
     * Whether the request is POST method?
     */
    public boolean isPostMethod() {
        return HttpUtils.isPostMethod(getRequest());
    }

    /**
     * Whether the request is GET method?
     */
    public boolean isGetMethod() {
        return HttpUtils.isGetMethod(getRequest());
    }

    /**
     * Whether the request is PUT method?
     */
    public boolean isPutMethod() {
        return HttpUtils.isPutMethod(getRequest());
    }

    /**
     * Whether the request is DELETE method?
     */
    public boolean isDeleteMethod() {
        return HttpUtils.isDeleteMethod(getRequest());
    }

    /**
     * Whether the request is PATCH method?
     */
    public boolean isPatchMethod() {
        return HttpUtils.isPatchMethod(getRequest());
    }

    /**
     * Get the byte[] content of the post request
     */
    public byte[] getPostBytes() throws IOException {
        return HttpUtils.getPostBytes(getRequest());
    }

    /**
     * Get the content of the post request
     */
    public String getPostString() throws IOException {
        try {
            return HttpUtils.getPostString(getRequest());
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    public String getJson() {
        return HttpUtils.getJson(getRequest());
    }

    public <V> V getJson(Class<V> clazz) {
        return getJson(TypeToken.get(clazz).getType());
    }

    public <V> V getJson(TypeToken<V> typeToken) {
        return getJson(typeToken.getType());
    }

    public <V> V getJson(Type typeOf) {
        return JsonUtils.fromJson(getJson(), typeOf);
    }

    public JsonObject getJsonObject() {
        return getJson(JsonObject.class);
    }

    public JsonArray getJsonArray() {
        return getJson(JsonArray.class);
    }

    public String getString(String name) {
        return getRequest().getParameter(name);
    }

    public String getString(String name, String defaultValue) {
        return StringUtils.defaultIfEmpty(getString(name), defaultValue);
    }

    public BigDecimal getDecimal(String name){
        return new BigDecimal(getString(name));
    }

    public BigDecimal getDecimal(String name, BigDecimal defaultValue){
        String value = getString(name);

        if(NumberUtils.isParsable(value))
            return new BigDecimal(value);

        return defaultValue;
    }

    public BigInteger getBigInteger(String name){
        return new BigInteger(getString(name));
    }

    public BigInteger getBigInteger(String name, BigInteger defaultValue){
        String value = getString(name);

        if(NumberUtils.isParsable(value))
            return new BigInteger(value);

        return defaultValue;
    }

    public long getLong(String name) {
        return Long.parseLong(getString(name));
    }

    public long getLong(String name, long defaultValue) {
        String value = getString(name);
        if (NumberUtils.isParsable(value))
            return Long.parseLong(value);

        return defaultValue;
    }

    public int getInt(String name) {
        return Integer.parseInt(getString(name));
    }

    public int getInt(String name, int defaultValue) {
        String value = getString(name);
        if (NumberUtils.isParsable(value))
            return Integer.parseInt(value);

        return defaultValue;
    }

    public boolean getBoolean(String name) {
        return BooleanUtils.toBoolean(getString(name));
    }

    public boolean getBoolean(String name, boolean defaultValue) {
        String value = getString(name);
        if (StringUtils.isEmpty(value))
            return defaultValue;

        return BooleanUtils.toBoolean(value);
    }

    public String getHeader(String name) {
        return getRequest().getHeader(name);
    }

    public String getHeader(String name, String defaultValue) {
        return StringUtils.defaultIfEmpty(getHeader(name), defaultValue);
    }

    public int getIntHeader(String name) {
        return getRequest().getIntHeader(name);
    }

    public int getIntHeader(String name, int defaultValue) {
        int value = getRequest().getIntHeader(name);
        return value == -1 ? defaultValue : value;
    }

    public long getDateHeader(String name) {
        return getRequest().getDateHeader(name);
    }

    public Enumeration<String> getHeaderNames() {
        return getRequest().getHeaderNames();
    }

    public Enumeration<String> getHeaders(String name) {
        return getRequest().getHeaders(name);
    }

    public String acceptLanguage(){
        return HttpUtils.getAcceptLanguage(getRequest());
    }

    public String userAgent(){
        return HttpUtils.getUserAgent(getRequest());
    }

    /**
     * Return current response object.
     */
    public HttpServletResponse getResponse() {
        return response;
    }

    /**
     * Return current session object.
     */
    public HttpSession getSession() {
        return getRequest().getSession();
    }

    /**
     * Get current Action object.
     */
    public static Action getActionContext() {
        return ACTION_THREAD_LOCAL.get();
    }

    public static void setActionContext(HttpServletRequest request, HttpServletResponse response) {
        ACTION_THREAD_LOCAL.set(new Action(request, response));
    }

    public static void removeActionContext() {
        ACTION_THREAD_LOCAL.remove();
    }
}
