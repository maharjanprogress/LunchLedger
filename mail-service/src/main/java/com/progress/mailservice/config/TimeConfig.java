package com.progress.mailservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class TimeConfig {

    /** Used to skip emails whose content has expired (one-time codes); replaceable in tests. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
