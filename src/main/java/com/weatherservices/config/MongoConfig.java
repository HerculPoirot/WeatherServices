package com.weatherservices.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * Fills {@code @CreatedDate} fields. Kept out of the application class so web slice tests
 * ({@code @WebMvcTest}) don't need a MongoDB mapping context.
 */
@Configuration
@EnableMongoAuditing
public class MongoConfig {
}
