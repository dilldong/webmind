package org.mind.framework.security;

import lombok.RequiredArgsConstructor;
import org.mind.framework.Constant;
import org.mind.framework.security.filter.BasicPreCheckFilter;
import org.mind.framework.security.filter.OpaqueTokenAuthenticationFilter;
import org.mind.framework.util.ViewResolver;
import org.mind.framework.web.renderer.Render;
import org.mind.framework.web.renderer.TextRender;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 开启 Spring Web 安全支持
 *
 * @author Marcus
 * @version 1.0
 * @date 2026/11/25
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SpringSecurityConfig {

    private final BasicPreCheckFilter basicPreCheckFilter;
    private final OpaqueTokenAuthenticationFilter tokenAuthenticationFilter;

    /**
     * 作为标准密码哈希工具注入到业务 Service 层显式调用
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 不依赖 Cookie/Session 自动认证，关闭 csrf、session 登录
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                .authorizeHttpRequests(auth -> auth
                        // 放行路径
                        .requestMatchers(Constant.AUTH_PUBLIC_PATHS).permitAll()
                        .requestMatchers(Constant.DOC_WHITELIST).permitAll()

                        // 其他所有请求都需要认证
                        .anyRequest().authenticated()
                )

                // Controller 使用 json (Response<T>) 格式返回，下面可以保证 Security 也返回同类型格式
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) -> {
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            Render render = new TextRender(ViewResolver.response(HttpStatus.UNAUTHORIZED).toJson());
                            render.render(request, response);
                        })
                        .accessDeniedHandler((request, response, e) -> {
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            Render render = new TextRender(ViewResolver.response(HttpStatus.FORBIDDEN).toJson());
                            render.render(request, response);
                        })
                )

                // 过滤器顺序: BasicPreCheckFilter -> OpaqueTokenAuthenticationFilter -> UsernamePasswordAuthenticationFilter
                .addFilterBefore(tokenAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(basicPreCheckFilter, OpaqueTokenAuthenticationFilter.class);

        return http.build();
    }
}
