package com.showly.config;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.mongo.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MongoClientConfiguration {

    @Bean
    MongoClientSettingsBuilderCustomizer mongoServerSelectionTimeout() {
        return builder -> builder.applyToClusterSettings(
                settings -> settings.serverSelectionTimeout(5, TimeUnit.SECONDS));
    }
}
