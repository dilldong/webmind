package org.mind.framework.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Opaque Token 认证与设备强绑定过滤器
 *
 * @author Marcus
 * @version 1.0
 * @date 2026/11/25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpaqueTokenAuthenticationFilter extends AbstractDefaultFilter {

    @Override
    public void doStart(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        // Get bearer token
        String token = StringUtils.EMPTY;// bearerToken(request);

        // 未携带 Token，直接放行，由后续 Spring Security 鉴权决定是否需要登录
        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }

//        String requestDeviceId = StringUtils.EMPTY;
//        AuthUserPrincipal principal = redisAuthSessionComponent.findSession(token, requestDeviceId);

        // 校验 Token 有效性
//        if (principal == null) {
//            log.warn("Device mismatch or expired: {}", requestDeviceId);
//            throw new AuthorizationDeniedException(ResponseStatus.EXPIRED_MISMATCH_ERROR.desc);
//        }

        // 便于在后续业务层中获取当前已认证用户
//        SecurityContextHolder
//                .getContext()
//                .setAuthentication(
//                        new UsernamePasswordAuthenticationToken(principal, null, Collections.emptyList())
//                );

        filterChain.doFilter(request, response);
    }
}
