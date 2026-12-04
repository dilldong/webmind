package org.mind.framework.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.mind.framework.annotation.Filter;
import org.mind.framework.web.filter.AbstractHandlerFilter;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 注册安全过滤器链, 将安全能力交由 Spring Security 来完成
 *
 * @author Marcus
 * @version 1.0
 * @date 2026/11/25
 */
@Component
@Filter
@RequiredArgsConstructor
public class SecurityBridgeFilter extends AbstractHandlerFilter {

    private final FilterChainProxy securityFilterChain;

    @Override
    public void doStart(HttpServletRequest request,
                        HttpServletResponse response,
                        FilterChain filterChain) throws ServletException, IOException {

        // 将请求交给 Spring Security 的过滤器链
        securityFilterChain.doFilter(request, response, filterChain);
    }
}
