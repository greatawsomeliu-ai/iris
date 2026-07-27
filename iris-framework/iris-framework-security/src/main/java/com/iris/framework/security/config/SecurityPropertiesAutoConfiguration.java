package com.iris.framework.security.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@AutoConfiguration
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityPropertiesAutoConfiguration {
}
