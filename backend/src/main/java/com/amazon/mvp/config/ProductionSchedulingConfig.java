package com.amazon.mvp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables periodic maintenance tasks only when the production profile is active. */
@Configuration
@Profile("prod")
@EnableScheduling
public class ProductionSchedulingConfig {
}
