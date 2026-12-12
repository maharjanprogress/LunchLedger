package com.progress.lunchledger.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** {@code @Scheduled} jobs, e.g. deleting old email codes and the Gmail payment checks. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
