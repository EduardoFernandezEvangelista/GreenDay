package br.com.senai.greenday;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.PropertySource;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@PropertySource(value = "file:${GREENDAY_CONFIG_DIR:${user.home}}/.greenday/application.properties", ignoreResourceNotFound = true)
/**
 * Ponto de entrada da aplicação Spring Boot que inicializa todos os módulos do GreenDay.
 */
public class GreenDayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GreenDayApplication.class, args);
    }
}