package org.nageoffer.corpmind.gateway.client;

import java.util.Map;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.model.OAuthIdentity;
import org.nageoffer.corpmind.gateway.service.WechatOAuthService;
import org.nageoffer.corpmind.gateway.support.Digests;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * 微信 OAuth2：code 换 access_token/openid，再拉 userinfo；Redis 保证 code 单次使用。
 */
@Component
public class WechatOAuthClient implements WechatOAuthService {

    private final WebClient webClient;

    private final GatewayAuthProperties properties;

    private final StringRedisTemplate stringRedisTemplate;

    public WechatOAuthClient(WebClient wechatOAuthWebClient,
                             GatewayAuthProperties properties,
                             StringRedisTemplate stringRedisTemplate) {
        this.webClient = wechatOAuthWebClient;
        this.properties = properties;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public Mono<OAuthIdentity> exchangeCode(String code) {
        GatewayAuthProperties.WechatProperties wechat = properties.getOauth().getWechat();

        // 1. Redis SETNX：同一 code 仅允许一次兑换（微信 code 本身也一次性）
        String codeKey = "auth:oauth:wechat:code:" + Digests.sha256Hex(code);
        Boolean firstUse = stringRedisTemplate.opsForValue().setIfAbsent(codeKey, "using", properties.getJwt().getStateTokenTtl());
        if (!Boolean.TRUE.equals(firstUse)) {
            return Mono.error(new ClientException("wechat code has already been consumed"));
        }

        // 2. 调用微信 oauth2/access_token 接口
        return webClient.get()
                .uri(UriComponentsBuilder.fromHttpUrl(wechat.getAccessTokenUrl())
                        .queryParam("appid", wechat.getAppId())
                        .queryParam("secret", wechat.getAppSecret())
                        .queryParam("code", code)
                        .queryParam("grant_type", "authorization_code")
                        .build(true)
                        .toUri())
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("wechat oauth exchange failed")
                        .flatMap(body -> Mono.error(new ClientException(body))))
                .bodyToMono(Map.class)
                .flatMap(accessTokenResult -> {
                    // 3. 微信业务错误：删除占位键，允许运维区分（code 仍不可重用）
                    Object errcode = accessTokenResult.get("errcode");
                    if (errcode != null) {
                        stringRedisTemplate.delete(codeKey);
                        return Mono.error(new ClientException("wechat oauth exchange rejected: " + accessTokenResult.get("errmsg")));
                    }
                    String accessToken = asString(accessTokenResult.get("access_token"));
                    String openid = asString(accessTokenResult.get("openid"));
                    String unionid = asString(accessTokenResult.get("unionid"));
                    if (!StringUtils.hasText(accessToken) || !StringUtils.hasText(openid)) {
                        stringRedisTemplate.delete(codeKey);
                        return Mono.error(new ClientException("wechat oauth response missing access_token or openid"));
                    }
                    // 4. 标记 code 已消费，继续拉取用户信息（补全 unionid 等）
                    stringRedisTemplate.opsForValue().set(codeKey, "consumed", properties.getJwt().getStateTokenTtl());
                    return fetchUserInfo(accessToken, openid, unionid);
                });
    }

    private Mono<OAuthIdentity> fetchUserInfo(String accessToken, String openid, String exchangeUnionid) {
        GatewayAuthProperties.WechatProperties wechat = properties.getOauth().getWechat();
        return webClient.get()
                .uri(UriComponentsBuilder.fromHttpUrl(wechat.getUserInfoUrl())
                        .queryParam("access_token", accessToken)
                        .queryParam("openid", openid)
                        .queryParam("lang", "zh_CN")
                        .build(true)
                        .toUri())
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("wechat userinfo failed")
                        .flatMap(body -> Mono.error(new ClientException(body))))
                .bodyToMono(Map.class)
                .map(userInfo -> {
                    Object errcode = userInfo.get("errcode");
                    if (errcode != null) {
                        throw new ClientException("wechat userinfo rejected: " + userInfo.get("errmsg"));
                    }
                    String unionid = asString(userInfo.get("unionid"));
                    if (!StringUtils.hasText(unionid)) {
                        unionid = exchangeUnionid;
                    }
                    return OAuthIdentity.builder()
                            .provider("wechat_open")
                            .openid(openid)
                            .unionid(unionid)
                            .nickname(asString(userInfo.get("nickname")))
                            .build();
                });
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
