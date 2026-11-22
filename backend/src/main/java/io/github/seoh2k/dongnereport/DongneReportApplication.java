package io.github.seoh2k.dongnereport;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DongneReportApplication {

    public static void main(String[] args) {
        SpringApplication.run(DongneReportApplication.class, args);
    }
}
