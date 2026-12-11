package br.com.leme;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LemeApplication {

    public static void main(String[] args) {
        SpringApplication.run(LemeApplication.class, args);
    }
}
