package com.website.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.website.common.entity.SysUser;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 全局认证过滤器：
 * 1. 白名单路径直接放行（登录、注册等）；
 * 2. 其余路径要求携带 Bearer 登录凭证，从 Redis 读取并校验用户信息，
 *    命中后把 userId / username 塞进请求头透传给下游；
 * 3. 未命中返回统一结构 401。
 */
@Component
public class AuthGlobalFilter implements WebFilter, Ordered {

    /** 免鉴权路径 */
    private static final List<String> WHITELIST = List.of(
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh"
    );

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    /** 允许的前端源，与 globalcors 共用同一份配置 */
    private final List<String> allowedOrigins;

    public AuthGlobalFilter(ReactiveStringRedisTemplate redisTemplate,
                            ObjectMapper objectMapper,
                            @Value("${gateway.auth.allowed-origins}") List<String> allowedOrigins) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // 放行 CORS 预检：OPTIONS 不带 Authorization，交给网关的 CORS 处理
        if (HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }

        // 白名单直接放行
        if (WHITELIST.stream().anyMatch(path::equals)) {
            return chain.filter(exchange);
        }

        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }
        String token = auth.substring(7);

        // 从 Redis 读取并校验用户信息（token 即登录凭证，作为 key）
        return redisTemplate.opsForValue().get(token)
                .flatMap(json -> {
                    try {
                        SysUser user = objectMapper.readValue(json, SysUser.class);
                        // 把身份信息透传下去，下游服务不用再关心凭证细节
                        ServerHttpRequest mutated = exchange.getRequest().mutate()
                                .header("X-User-Id", String.valueOf(user.getId()))
                                .header("X-User-Name", user.getUsername())
                                .build();
                        return chain.filter(exchange.mutate().request(mutated).build());
                    } catch (Exception e) {
                        return unauthorized(exchange);
                    }
                })
                .switchIfEmpty(unauthorized(exchange));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        // 本过滤器早于网关的跨域处理执行，直接写回的响应不会自动带跨域头。
        // 浏览器一旦拦掉这个 401，前端就只能看到「Network Error」，无法自动登出，所以这里手动补上。
        String origin = exchange.getRequest().getHeaders().getOrigin();
        if (origin != null && allowedOrigins.contains(origin)) {
            response.getHeaders().setAccessControlAllowOrigin(origin);
            response.getHeaders().setAccessControlAllowCredentials(true);
            response.getHeaders().add(HttpHeaders.VARY, HttpHeaders.ORIGIN);
        }

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(Result.fail(ResultCode.UNAUTHORIZED));
        } catch (JsonProcessingException e) {
            bytes = "{\"code\":40100,\"message\":\"未登录或登录已过期\"}"
                    .getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // 早于默认的网关过滤链执行
        return -100;
    }
}
