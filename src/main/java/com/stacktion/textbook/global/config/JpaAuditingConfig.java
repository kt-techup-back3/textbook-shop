package com.stacktion.textbook.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** BaseTimeEntity의 생성일·수정일을 자동으로 채워 줍니다. */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
