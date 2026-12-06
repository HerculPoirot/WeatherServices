package com.weatherservices;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class WeatherApplication {
// This class uses to run project
    public static void main(String[] args) {
        SpringApplication.run(WeatherApplication.class, args);
    }
}
