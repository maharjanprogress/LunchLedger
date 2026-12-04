package com.progress.lunchledger.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** {@code @Scheduled} jobs, e.g. deleting old email codes. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
