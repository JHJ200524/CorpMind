/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.nageoffer.corpmind.user.core;

import com.alibaba.ttl.TransmittableThreadLocal;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;

/**
 * 用户上下文
 */
public final class UserContext {

    private static final ThreadLocal<UserInfoDTO> USER_THREAD_LOCAL = new TransmittableThreadLocal<>();

    /**
     * 设置用户至上下文
     *
     * @param user 用户详情信息
     */
    public static void setUser(UserInfoDTO user) {
        USER_THREAD_LOCAL.set(user);
    }

    /**
     * 获取上下文中用户 ID
     *
     * @return 用户 ID
     */
    public static String getUserId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getUserId).orElse(null);
    }

    /**
     * 获取上下文中角色集合（基于 role 字段逗号分隔）
     *
     * @return 角色集合，不为 null
     */
    public static Set<String> getRoles() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        if (userInfoDTO == null || userInfoDTO.getRole() == null || userInfoDTO.getRole().isEmpty()) {
            return Collections.emptySet();
        }
        return Set.of(userInfoDTO.getRole().split( ","));
    }

    /**
     * 获取上下文中部门ID
     *
     * @return 部门ID
     */
    public static String getDepartmentId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getDepartmentId).orElse(null);
    }
    /**
     * 获取上下文中数据域隔离ID
     *
     * @return 数据域隔离ID
     */
    public static Set<String>  getDomainId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        if (userInfoDTO == null || userInfoDTO.getDomainId() == null || userInfoDTO.getDomainId().isBlank()) {
            return Collections.emptySet();
        }
        return Set.of(userInfoDTO.getDomainId().split( ","));
    }
    /**
     * 清理用户上下文
     */
    public static void removeUser() {
        USER_THREAD_LOCAL.remove();
    }
}
