package com.iris.gateway.config;

import com.iris.framework.cache.helper.CacheHelper;
import com.iris.framework.security.config.SecurityProperties;
import com.iris.framework.security.token.JwtTokenService;
import com.iris.gateway.filter.GatewayAuthFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class GatewaySecurityConfig {

    @Bean
    public JwtTokenService jwtTokenService(SecurityProperties securityProperties) {
        return new JwtTokenService(securityProperties);
    }

    @Bean
    public GatewayAuthFilter gatewayAuthFilter(JwtTokenService jwtTokenService,
                                               CacheHelper cacheHelper,
                                               SecurityProperties securityProperties) {
        return new GatewayAuthFilter(jwtTokenService, cacheHelper, securityProperties);
    }
}
