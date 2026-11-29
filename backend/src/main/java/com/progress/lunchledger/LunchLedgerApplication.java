package com.progress.lunchledger;

import com.progress.lunchledger.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableConfigurationProperties(AppProperties.class)
public class LunchLedgerApplication {

    public static void main(String[] args) {
        SpringApplication.run(LunchLedgerApplication.class, args);
    }
}
