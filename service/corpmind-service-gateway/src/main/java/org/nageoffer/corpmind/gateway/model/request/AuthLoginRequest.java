package org.nageoffer.corpmind.gateway.model.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AuthLoginRequest {

    @NotBlank
    private String grantType;

    /**
     * 用户名
     * 仅【password模式】必填
     */
    private String username;

    /**
     * 用户密码
     * 仅【password模式】必填，后端使用BCrypt加密校验
     */
    private String password;

    /**
     * 微信授权码
     * 仅【wechat模式】必填，微信回调返回的code，网关控制单次消费
     */
    private String code;

    /**
     * 微信OAuth防重放参数
     * 仅【wechat模式】必填，签名JWT随机串，Redis校验一次性使用
     */
    private String state;

    /**
     * 微信回调地址
     * 仅【wechat模式】必填，用于校验与微信开放平台配置的地址一致性
     */
    private String redirectUri;

    /**
     * 客户端ID
     * 所有模式必填，用于绑定Refresh Token，区分不同客户端（APP/网页/小程序）
     */
    private String clientId;

    /**
     * 设备指纹哈希
     * 所有模式必填，与Refresh Token强绑定，防止令牌被盗用
     * 刷新时校验不匹配会直接吊销令牌
     */
    private String deviceHash;
}
