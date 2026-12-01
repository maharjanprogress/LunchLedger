package com.progress.lunchledger.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** {@code @Async} methods run on Spring Boot's application task executor. Used to hand emails to Kafka. */
@Configuration
@EnableAsync
public class AsyncConfig {
}
