package org.mind.framework;

/**
 *
 * @author Marcus
 * @version 1.0
 * @date 2026/12/1
 */
public final class Constant {

    public static final String BEARER_PREFIX = "Bearer ";

    /**
     * 免前置 Header 头: deviceId/timestamp/requestId 校验的白名单路径
     */
    public static final String[] DOC_WHITELIST = {
            "/v3/api-docs",
            "/api-docs",
            "/api-docs/assets/*"
    };

    /**
     * 免登录态认证的接口（仍需经过 BasicPreCheckFilter 校验）
     */
    public static final String[] AUTH_PUBLIC_PATHS = {
            "/api/auth/**"
    };
}
