package com.byteforge.setorabackend.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

// caches are defined in application.properties (spring.cache.*), backed by Caffeine
@Configuration
@EnableCaching
public class CacheConfig {}
