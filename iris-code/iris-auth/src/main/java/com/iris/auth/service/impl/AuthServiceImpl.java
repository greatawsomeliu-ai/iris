package com.iris.auth.service.impl;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import com.iris.api.system.dto.VerifyLoginRequest;
import com.iris.api.system.feign.SystemUserAuthFeignClient;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.auth.dto.CaptchaVo;
import com.iris.auth.dto.LoginRequest;
import com.iris.auth.dto.LoginResponse;
import com.iris.auth.dto.RefreshRequest;
import com.iris.auth.dto.RegisterRequest;
import com.iris.auth.service.AuthService;
import com.iris.framework.cache.constant.RedisKeyConstants;
import com.iris.framework.cache.helper.CacheHelper;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.ResultUtils;
import com.iris.framework.security.config.SecurityProperties;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.model.TokenPair;
import com.iris.framework.security.token.JwtTokenService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final JwtTokenService jwtTokenService;
    private final CacheHelper cacheHelper;
    private final SecurityProperties securityProperties;
    private final SystemUserAuthFeignClient systemUserAuthFeignClient;

    @Override
    public CaptchaVo createCaptcha() {
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(120, 40, 4, 40);
        String code = captcha.getCode();
        String captchaId = UUID.randomUUID().toString().replace("-", "");
        cacheHelper.set(
                String.format(RedisKeyConstants.AUTH_CAPTCHA, captchaId),
                code.toLowerCase(Locale.ROOT),
                RedisKeyConstants.AUTH_CAPTCHA_TTL
        );
        CaptchaVo vo = new CaptchaVo();
        vo.setCaptchaId(captchaId);
        vo.setImageBase64("data:image/png;base64," + captcha.getImageBase64());
        return vo;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        validateLoginRequest(request);
        verifyCaptcha(request.getCaptchaId(), request.getCaptchaCode());

        VerifyLoginRequest verifyRequest = new VerifyLoginRequest();
        verifyRequest.setUsername(request.getUsername());
        verifyRequest.setPassword(request.getPassword());

        LoginUserVo userVo = ResultUtils.unwrap(systemUserAuthFeignClient.verify(verifyRequest));
        if (userVo == null || userVo.getUserId() == null) {
            throw new BizException("用户名或密码错误");
        }

        LoginUser loginUser = buildLoginUser(userVo);
        TokenPair tokenPair = jwtTokenService.generateTokenPair(loginUser);
        cacheLoginState(loginUser, tokenPair);
        return buildLoginResponse(loginUser, tokenPair);
    }

    @Override
    public LoginResponse register(RegisterRequest request) {
        validateRegisterRequest(request);
        verifyCaptcha(request.getCaptchaId(), request.getCaptchaCode());

        com.iris.api.system.dto.RegisterRequest body = new com.iris.api.system.dto.RegisterRequest();
        body.setUsername(request.getUsername());
        body.setPassword(request.getPassword());
        body.setEmail(request.getEmail());
        body.setNickname(request.getNickname());

        LoginUserVo userVo = ResultUtils.unwrap(systemUserAuthFeignClient.register(body));
        if (userVo == null || userVo.getUserId() == null) {
            throw new BizException("注册失败");
        }

        LoginUser loginUser = buildLoginUser(userVo);
        TokenPair tokenPair = jwtTokenService.generateTokenPair(loginUser);
        cacheLoginState(loginUser, tokenPair);
        return buildLoginResponse(loginUser, tokenPair);
    }

    @Override
    public LoginResponse refresh(RefreshRequest request) {
        if (request == null || !StringUtils.hasText(request.getRefreshToken())) {
            throw new BizException("refreshToken 不能为空");
        }

        String refreshToken = request.getRefreshToken();
        Claims claims = parseRefreshClaims(refreshToken);

        String userId = claims.getSubject();
        if (!StringUtils.hasText(userId)) {
            throw new BizException("refreshToken 无效");
        }

        String refreshKey = String.format(RedisKeyConstants.AUTH_REFRESH, userId);
        Optional<String> storedRefreshToken = cacheHelper.get(refreshKey);
        if (storedRefreshToken.isEmpty() || !refreshToken.equals(storedRefreshToken.get())) {
            throw new BizException("refreshToken 已失效");
        }

        String username = claims.get("username", String.class);
        if (!StringUtils.hasText(username)) {
            throw new BizException("refreshToken 无效");
        }

        LoginUserVo userVo = ResultUtils.unwrap(systemUserAuthFeignClient.loadLoginUser(username));
        if (userVo == null || userVo.getUserId() == null) {
            throw new BizException("用户不存在或已禁用");
        }

        cacheHelper.get(String.format(RedisKeyConstants.AUTH_SESSION, userId))
                .ifPresent(this::blacklistAccessToken);

        LoginUser loginUser = buildLoginUser(userVo);
        TokenPair tokenPair = jwtTokenService.generateTokenPair(loginUser);
        cacheLoginState(loginUser, tokenPair);

        return buildLoginResponse(loginUser, tokenPair);
    }

    @Override
    public void logout(String accessToken, String refreshToken) {
        String userId = null;

        if (StringUtils.hasText(refreshToken)) {
            try {
                Claims claims = jwtTokenService.parseClaimsAllowExpired(refreshToken);
                userId = claims.getSubject();
            } catch (Exception ignored) {
                // ignore invalid refresh
            }
        }

        if (StringUtils.hasText(accessToken)) {
            try {
                Claims claims = jwtTokenService.parseClaimsAllowExpired(accessToken);
                if (jwtTokenService.isAccessClaims(claims)) {
                    blacklistAccessToken(claims);
                    if (!StringUtils.hasText(userId)) {
                        userId = claims.getSubject();
                    }
                }
            } catch (Exception ignored) {
                // ignore invalid access
            }
        }

        if (StringUtils.hasText(userId)) {
            clearUserAuthCache(userId);
        }
    }

    private void verifyCaptcha(String captchaId, String captchaCode) {
        if (!StringUtils.hasText(captchaId) || !StringUtils.hasText(captchaCode)) {
            throw new BizException("请输入验证码");
        }
        String key = String.format(RedisKeyConstants.AUTH_CAPTCHA, captchaId.trim());
        Optional<String> stored = cacheHelper.get(key);
        cacheHelper.delete(key);
        if (stored.isEmpty()) {
            throw new BizException("验证码已过期，请刷新后重试");
        }
        if (!stored.get().equalsIgnoreCase(captchaCode.trim())) {
            throw new BizException("验证码错误");
        }
    }

    private Claims parseRefreshClaims(String refreshToken) {
        try {
            if (!jwtTokenService.isRefreshToken(refreshToken)) {
                throw new BizException("refreshToken 无效");
            }
            return jwtTokenService.parseToken(refreshToken);
        } catch (BizException ex) {
            throw ex;
        } catch (ExpiredJwtException ex) {
            throw new BizException("refreshToken 已过期");
        } catch (JwtException ex) {
            throw new BizException("refreshToken 无效");
        }
    }

    private void blacklistAccessToken(String accessToken) {
        try {
            Claims claims = jwtTokenService.parseClaimsAllowExpired(accessToken);
            if (jwtTokenService.isAccessClaims(claims)) {
                blacklistAccessToken(claims);
            }
        } catch (Exception ignored) {
            // ignore
        }
    }

    private void blacklistAccessToken(Claims claims) {
        String key = String.format(RedisKeyConstants.AUTH_BLACKLIST, jwtTokenService.resolveBlacklistId(claims));
        cacheHelper.set(key, "1", jwtTokenService.remainingTtl(claims));
    }

    private void clearUserAuthCache(String userId) {
        cacheHelper.delete(String.format(RedisKeyConstants.AUTH_REFRESH, userId));
        cacheHelper.delete(String.format(RedisKeyConstants.AUTH_SESSION, userId));
    }

    private void validateLoginRequest(LoginRequest request) {
        if (request == null || !StringUtils.hasText(request.getUsername())) {
            throw new BizException("用户名不能为空");
        }
        if (!StringUtils.hasText(request.getPassword())) {
            throw new BizException("密码不能为空");
        }
    }

    private void validateRegisterRequest(RegisterRequest request) {
        if (request == null || !StringUtils.hasText(request.getUsername())) {
            throw new BizException("账号不能为空");
        }
        if (!StringUtils.hasText(request.getPassword())) {
            throw new BizException("密码不能为空");
        }
        if (!StringUtils.hasText(request.getEmail())) {
            throw new BizException("邮箱不能为空");
        }
    }

    private LoginUser buildLoginUser(LoginUserVo userVo) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(userVo.getUserId());
        loginUser.setUsername(userVo.getUsername());
        List<String> roles = userVo.getRoles() == null ? Collections.emptyList() : userVo.getRoles();
        List<String> permissions = userVo.getPermissions() == null ? Collections.emptyList() : userVo.getPermissions();
        loginUser.setRoles(roles);
        loginUser.setPermissions(permissions);
        return loginUser;
    }

    private void cacheLoginState(LoginUser loginUser, TokenPair tokenPair) {
        String userId = String.valueOf(loginUser.getUserId());
        cacheHelper.set(String.format(RedisKeyConstants.AUTH_REFRESH, userId), tokenPair.getRefreshToken(), securityProperties.getRefreshTokenExpire());
        cacheHelper.set(String.format(RedisKeyConstants.AUTH_SESSION, userId), tokenPair.getAccessToken(), securityProperties.getAccessTokenExpire());
    }

    private LoginResponse buildLoginResponse(LoginUser loginUser, TokenPair tokenPair) {
        LoginResponse response = new LoginResponse();
        response.setTokenPair(tokenPair);
        response.setUserId(loginUser.getUserId());
        response.setUsername(loginUser.getUsername());
        return response;
    }
}