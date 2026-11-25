package com.arknights.wiki;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 明日方舟·集成战略 Wiki 后端启动类。
 */
@EnableAsync
@SpringBootApplication
public class ArknightsWikiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ArknightsWikiApplication.class, args);
    }
}
