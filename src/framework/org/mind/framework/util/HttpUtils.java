package org.mind.framework.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.mind.framework.exception.BaseException;
import org.mind.framework.exception.RequestBodyTooLargeException;
import org.mind.framework.exception.ThrowProvider;
import org.mind.framework.web.Action;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestMethod;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * The common tools for HttpServletRequest
 *
 * @author marcus
 */
public class HttpUtils {
    private static final Pattern SESSION_ID_PARAMETER = Pattern.compile(";jsessionid=[^/;]*");
    private static final String REQUEST_URI = "webmind_request_uri";
    private static final String REQUEST_URL = "webmind_request_url";
    private static final String SERVER_URL = "webmind_request_server";
    private static final String REQUEST_IP = "webmind_request_ip";
    private static final String REQUEST_COUNTRY_CODE = "webmind_request_country_code";

    public static final String GZIP = "gzip";
    public static final String MIME_JAVASCRIPT = "application/x-javascript";

    public static void clearRequestAttribute(HttpServletRequest request) {
        request.removeAttribute(REQUEST_URI);
        request.removeAttribute(REQUEST_URL);
        request.removeAttribute(SERVER_URL);
        request.removeAttribute(REQUEST_IP);
        request.removeAttribute(REQUEST_COUNTRY_CODE);
        request.removeAttribute(BaseException.EXCEPTION_REQUEST);
        request.removeAttribute(BaseException.SYS_EXCEPTION);
        RequestBody.clear(request);
    }

    /**
     * Returns the request path used to select an action
     */
    public static String getURI(HttpServletRequest request, boolean... forAttr) {
        if (useCachedAttributes(forAttr)) {
            String uri = (String) request.getAttribute(REQUEST_URI);
            if (StringUtils.isNotEmpty(uri))
                return uri;
        }

        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();

        if (uri.startsWith(contextPath))
            uri = uri.substring(contextPath.length());

        if (uri.contains(";jsessionid="))
            uri = SESSION_ID_PARAMETER.matcher(uri).replaceAll(StringUtils.EMPTY);

        if (uri.length() > 1 && uri.endsWith(IOUtils.DIR_SEPARATOR))
            uri = uri.substring(0, uri.length() - 1);

        request.setAttribute(REQUEST_URI, uri);
        return uri;
    }

    public static String getURL(HttpServletRequest request, boolean... forAttr) {
        if (useCachedAttributes(forAttr)) {
            String url = (String) request.getAttribute(REQUEST_URL);
            if (StringUtils.isNotEmpty(url))
                return url;
        }

        String url = getServerName(request, forAttr) + request.getContextPath() + getURI(request, forAttr);
        request.setAttribute(REQUEST_URL, url);
        return url;
    }

    public static String getServerName(HttpServletRequest request, boolean... forAttr) {
        if (useCachedAttributes(forAttr)) {
            String url = (String) request.getAttribute(SERVER_URL);
            if (StringUtils.isNotEmpty(url))
                return url;
        }

        String scheme = request.getScheme();
        int port = request.getServerPort();

        StringBuilder urlBuilder =
                new StringBuilder()
                        .append(scheme)
                        .append("://")
                        .append(request.getServerName());

        if (("http".equals(scheme) && port != 80) || ("https".equals(scheme) && port != 443))
            urlBuilder.append(':').append(port);

        String url = urlBuilder.toString();
        request.setAttribute(SERVER_URL, url);
        return url;
    }

    public static String getRequestIP(Action action, boolean... forAttr) {
        return getRequestIP(action.getRequest(), forAttr);
    }

    /**
     * Return the client's actual request address.
     */
    public static String getRequestIP(HttpServletRequest request, boolean... forAttr) {
        if (useCachedAttributes(forAttr)) {
            String ip = (String) request.getAttribute(REQUEST_IP);
            if (StringUtils.isNotEmpty(ip))
                return ip;
        }

        // for cloudflare header
        String ip = request.getHeader("CF-Connecting-IP");
        if (StringUtils.isNotEmpty(ip)){
            request.setAttribute(REQUEST_IP, ip);
            return ip;
        }

        // for cloudflare header
        ip = request.getHeader("True-Client-IP");
        if (StringUtils.isNotEmpty(ip)){
            request.setAttribute(REQUEST_IP, ip);
            return ip;
        }

        ip = request.getHeader("X-Forwarded-For");
        if (StringUtils.isNotEmpty(ip)) {
            ip = getRemoteIpFromForward(ip);
            request.setAttribute(REQUEST_IP, ip);
            return ip;
        }

        ip = request.getHeader("X-Real-IP");
        if (StringUtils.isEmpty(ip))
            ip = request.getRemoteAddr();

        request.setAttribute(REQUEST_IP, ip);
        return ip;
    }

    public static String getRequestCountryCode(Action action, boolean... forAttr) {
        return getRequestCountryCode(action.getRequest(), forAttr);
    }

    public static String getRequestCountryCode(HttpServletRequest request, boolean... forAttr) {
        if (useCachedAttributes(forAttr)) {
            String countryCode = (String) request.getAttribute(REQUEST_COUNTRY_CODE);
            if (StringUtils.isNotEmpty(countryCode))
                return countryCode;
        }

        // for cloudflare header
        String countryCode = request.getHeader("CF-IPCountry");
        request.setAttribute(REQUEST_COUNTRY_CODE, countryCode);
        return countryCode;
    }

    private static boolean useCachedAttributes(boolean[] forAttr) {
        return ArrayUtils.isEmpty(forAttr) || forAttr[0];
    }

    public static String getAcceptLanguage(HttpServletRequest request){
        return request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
    }

    public static String getUserAgent(HttpServletRequest request){
        return request.getHeader(HttpHeaders.USER_AGENT);
    }

    public static String getJson(HttpServletRequest request) {
        String body = getPostString(request);
        return parseJsonBody(body) == null ? null : body;
    }

    private static JsonElement parseJsonBody(String body) {
        try {
            JsonElement json = JsonUtils.fromJson(body, JsonElement.class);
            return json != null && (json.isJsonObject() || json.isJsonArray()) ? json : null;
        } catch (JsonParseException ignored) {
            return null;
        }
    }

    /**
     * Returns the request body as UTF-8 text, or an empty string for an empty body.
     * A false cache flag decodes the buffered bytes again.
     *
     * @throws UncheckedIOException if the body cannot be read
     * @throws RequestBodyTooLargeException if the body exceeds the configured limit
     */
    public static String getPostString(HttpServletRequest request, boolean... forAttr) {
        try {
            return RequestBody.forRequest(request).readText(request, useCachedAttributes(forAttr));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Returns a copy of the request body bytes, or null for an empty body.
     *
     * @throws IOException if the body cannot be read
     * @throws RequestBodyTooLargeException if the body exceeds the configured limit
     */
    public static byte[] getPostBytes(HttpServletRequest request) throws IOException {
        return RequestBody.forRequest(request).copyBytes(request);
    }

    /**
     * check current request
     */
    public static boolean isMultipartRequest(HttpServletRequest request) {
        return isPostMethod(request) && org.apache.commons.lang3.Strings.CI.startsWith(request.getContentType(), "multipart/");
    }

    public static String encodeURIComponent(String value) {
        if (StringUtils.isEmpty(value))
            return value;

        // 在JS中，encodeURIComponent会保留一些特定字符
        try {
            String encode = URLEncoder.encode(value, StandardCharsets.UTF_8.name());
            return StringUtils.replaceEach(encode,
                    new String[]{"+", "%27", "%7E", "%28", "%29", "%21"},
                    new String[]{"%20", "'", "~", "(", ")", "!"});
        } catch (UnsupportedEncodingException e) {
            ThrowProvider.doThrow(e);
            return null;
        }
    }

    public static String encodeURI(String value) {
        if (StringUtils.isEmpty(value))
            return value;

        // 在JS中，encodeURI会保留一些特定字符
        try {
            String encode = URLEncoder.encode(value, StandardCharsets.UTF_8.name());
            return StringUtils.replaceEach(encode,
                    new String[]{"%23", "%3F"},
                    new String[]{"#", "?"});
        } catch (UnsupportedEncodingException e) {
            ThrowProvider.doThrow(e);
            return null;
        }
    }

    public static String decodeURI(String value) {
        if (StringUtils.isEmpty(value))
            return value;

        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            ThrowProvider.doThrow(e);
            return null;
        }
    }

    /**
     * Whether the request is POST method?
     */
    public static boolean isPostMethod(HttpServletRequest request) {
        return RequestMethod.POST.name().equalsIgnoreCase(request.getMethod());
    }

    /**
     * Whether the request is GET method?
     */
    public static boolean isGetMethod(HttpServletRequest request) {
        return RequestMethod.GET.name().equalsIgnoreCase(request.getMethod());
    }

    /**
     * Whether the request is PUT method?
     */
    public static boolean isPutMethod(HttpServletRequest request) {
        return RequestMethod.PUT.name().equalsIgnoreCase(request.getMethod());
    }

    /**
     * Whether the request is DELETE method?
     */
    public static boolean isDeleteMethod(HttpServletRequest request) {
        return RequestMethod.DELETE.name().equalsIgnoreCase(request.getMethod());
    }

    /**
     * Whether the request is PATCH method?
     */
    public static boolean isPatchMethod(HttpServletRequest request) {
        return RequestMethod.PATCH.name().equalsIgnoreCase(request.getMethod());
    }

    /**
     * 从 HTTP Header 中截取客户端连接 IP 地址。如果经过多次反向代理，
     * 在请求头中获得的是以“,&lt;SP&gt;”分隔 IP 地址链，第一段为客户端 IP 地址。
     *
     * @return 客户端源 IP 地址
     */
    private static String getRemoteIpFromForward(String xforwardIp) {
        //从 HTTP 请求头中获取转发过来的 IP 地址链
        int commaOffset = xforwardIp.indexOf(',');
        if (commaOffset < 0)
            return xforwardIp;

        return xforwardIp.substring(0, commaOffset);
    }
}
