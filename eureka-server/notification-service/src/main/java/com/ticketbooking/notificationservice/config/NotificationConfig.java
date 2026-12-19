package com.ticketbooking.notificationservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class NotificationConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
