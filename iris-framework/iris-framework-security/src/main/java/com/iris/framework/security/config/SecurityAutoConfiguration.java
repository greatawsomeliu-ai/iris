package com.iris.framework.security.config;

import com.iris.framework.security.handler.SecurityAccessDeniedHandler;
import com.iris.framework.security.handler.SecurityAuthenticationEntryPoint;
import com.iris.framework.security.service.RbacUserDetailsService;
import com.iris.framework.security.service.SecurityUserContextService;
import com.iris.framework.security.token.JwtTokenService;
import com.iris.framework.security.web.GatewayUserContextFilter;
import com.iris.framework.security.web.InternalApiFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.DispatcherServlet;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(DispatcherServlet.class)
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JwtTokenService jwtTokenService(SecurityProperties securityProperties) {
        return new JwtTokenService(securityProperties);
    }

    @Bean
    @ConditionalOnMissingBean
    public SecurityUserContextService securityUserContextService() {
        return new SecurityUserContextService();
    }

    @Bean
    @ConditionalOnMissingBean
    public UserDetailsService userDetailsService(SecurityUserContextService securityUserContextService) {
        return new RbacUserDetailsService(securityUserContextService);
    }

    @Bean
    @ConditionalOnMissingBean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    @ConditionalOnMissingBean
    public GatewayUserContextFilter gatewayUserContextFilter(SecurityProperties securityProperties) {
        return new GatewayUserContextFilter(securityProperties);
    }

    @Bean
    @ConditionalOnMissingBean
    public InternalApiFilter internalApiFilter(SecurityProperties securityProperties) {
        return new InternalApiFilter(securityProperties);
    }

    @Bean
    @ConditionalOnMissingBean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   GatewayUserContextFilter gatewayUserContextFilter,
                                                   InternalApiFilter internalApiFilter) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
            .cors(Customizer.withDefaults())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(new SecurityAuthenticationEntryPoint())
                .accessDeniedHandler(new SecurityAccessDeniedHandler()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/auth/**",
                    "/internal/**",
                    "/actuator/**",
                    "/error",
                    "/agent/**"
                ).permitAll()
                .anyRequest().authenticated())
            .addFilterBefore(internalApiFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(gatewayUserContextFilter, UsernamePasswordAuthenticationFilter.class)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable);
        return http.build();
    }
}
