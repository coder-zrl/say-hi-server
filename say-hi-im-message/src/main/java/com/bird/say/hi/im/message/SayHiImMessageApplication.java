package com.bird.say.hi.im.message;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.context.config.annotation.RefreshScope;

@SpringBootApplication
@EnableDiscoveryClient
@RefreshScope
@MapperScan("com.bird.say.hi.im.message.mapper")
public class SayHiImMessageApplication {

    public static void main(String[] args) {
        SpringApplication.run(SayHiImMessageApplication.class, args);
    }
}
