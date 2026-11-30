package com.nirvana.auth.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, SessionProperties.class, InternalTokenProperties.class})
public class JwtConfiguration {
}
