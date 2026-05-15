package org.nageoffer.corpmind.gateway.model;

import java.time.Instant;
import lombok.Builder;

/**
 * RefreshToken 存储记录实体
 * 用途：用于无感刷新 AccessToken、安全管理刷新令牌、实现单点登出、顶号下线、令牌吊销
 * 通常存储在 Redis / 数据库中
 */
@Builder
public record RefreshTokenRecord(

        /**
         * 当前 RefreshToken 唯一标识 ID
         * 每个刷新令牌都有独立 ID
         */
        String tokenId,

        /**
         * 令牌家族 ID
         * 同一用户、同一设备、同一客户端 生成的所有 RefreshToken 共享同一个 familyId
         * 用于批量下线该设备/该用户的所有令牌
         */
        String familyId,

        /**
         * 父级令牌 ID
         * 刷新后生成的新 RT 会记录上一个 RT 的 ID，形成链式结构，便于安全审计
         */
        String parentTokenId,

        /**
         * 用户唯一标识
         */
        String userId,

        /**
         * 客户端 ID（区分端：PC、小程序、APP、Web）
         */
        String clientId,

        /**
         * 设备指纹/设备哈希
         * 用于识别设备，防止跨设备盗用 RT
         */
        String deviceHash,

        /**
         * RefreshToken 密文哈希
         * 不存原文，只存哈希，提高安全性
         */
        String tokenHash,

        /**
         * Token 版本号
         * 与用户信息版本一致，版本变化则旧 RT 全部失效
         */
        long tokenVersion,

        /**
         * 对应 AccessToken 的 JTI（JWT 唯一 ID）
         * 用于 AT/RT 关联绑定、实现联动失效
         */
        String accessJti,

        /**
         * 对应 AccessToken 过期时间
         */
        Instant accessExpiresAt,

        /**
         * 令牌状态
         * 例如：active（有效）、revoked（已吊销）、expired（已过期）
         */
        String status,

        /**
         * 当前 RefreshToken 过期时间
         */
        Instant expiresAt
) {
}