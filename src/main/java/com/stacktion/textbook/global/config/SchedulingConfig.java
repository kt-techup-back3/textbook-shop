package com.stacktion.textbook.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** @Scheduled(정해진 간격으로 실행) 기능 켜기 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
