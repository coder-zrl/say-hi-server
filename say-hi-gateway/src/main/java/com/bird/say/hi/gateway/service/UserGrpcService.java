package com.bird.say.hi.gateway.service;

import com.bird.say.hi.gateway.controller.request.RegisterRequest;
import com.bird.say.hi.gateway.controller.response.RegisterResponse;
import com.bird.say.hi.gateway.model.UserInfo;
import com.bird.say.hi.gateway.common.BusinessException;
import com.bird.say.hi.sdk.common.ErrorCode;
import com.bird.say.hi.user.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import cn.dev33.satoken.stp.StpUtil;

/**
 * <p>
 * User 服务
 * 直接调用 UserService 处理业务逻辑
 * </p>
 *
 * @author Bird
 * @since 2025-10-31
 */
@Slf4j
@Service
public class UserGrpcService {
    @Resource
    private UserService userService;

    /**
     * 用户注册
     *
     * @param request 注册请求
     * @return 注册响应
     */
    public RegisterResponse register(RegisterRequest request) {
        // 直接调用 UserService
        com.bird.say.hi.im.sdk.RegisterResponse register = userService.register(request.getUsername(), request.getPassword(), null);

        // 检查错误码，使用error_code.proto中的定义
        if (register == null || register.getErrorCode() != ErrorCode.SUCCESS) {
            throw new BusinessException("用户注册失败");
        }

        // 转换响应
        UserInfo userInfo = UserInfo.builder()
            .userId(register.getUserId())
            .nickName(register.getUserInfo().getNickName())
            .avatar(register.getUserInfo().getAvatar())
            .build();

        return RegisterResponse.builder()
            .tokenInfo(StpUtil.getTokenInfo())
            .userInfo(userInfo)
            .build();
    }
}
