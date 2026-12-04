package org.mind.framework.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.mind.framework.Constant;
import org.mind.framework.util.HttpUtils;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 *
 * @author Marcus
 * @version 1.0
 * @date 2026/11/25
 */
@Slf4j
@Component
public class BasicPreCheckFilter extends AbstractDefaultFilter {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();
    private static final Pattern DEVICE_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{8,64}$");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 1. 放行跨域预检请求
        if (HttpMethod.OPTIONS.matches(request.getMethod()))
            return true;

        // 2. 放行白名单路径
        String uri = HttpUtils.getURI(request);
        for (String pattern : Constant.DOC_WHITELIST) {
            if (PATH_MATCHER.match(pattern, uri))
                return true;
        }
        return false;
    }

    @Override
    public void doStart(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String uri = HttpUtils.getURI(request);
        Long time = Long.parseLong(request.getHeader("X-Timestamp"));

        // time 时间戳验证
        if (time == null) {
            log.warn("Time parameter error: {}", uri);
            renderToFinish(request, response, HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        // check isTimestampFresh

        // check header
        String deviceId = StringUtils.EMPTY;
        String requestId = StringUtils.EMPTY;

        if (StringUtils.isAnyBlank(deviceId, requestId)) {
            log.warn("Missing header parameter: 'X-Device-Id' or 'X-Request-Id''");
            renderToFinish(request, response, HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        // deviceId 格式校验
        if (!DEVICE_ID_PATTERN.matcher(deviceId).matches()) {
            log.warn("deviceId parameter error: {} - [{}]", deviceId, uri);
            renderToFinish(request, response, HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        filterChain.doFilter(request, response);
    }
}
