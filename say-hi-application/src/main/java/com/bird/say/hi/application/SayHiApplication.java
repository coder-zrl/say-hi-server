package com.bird.say.hi.application;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.ComponentScan;

/**
 * <p>
 * Say Hi 应用启动类
 * 单体架构统一入口，负责初始化所有模块的 Bean
 * </p>
 *
 * @author Bird
 * @since 2025-01-02
 */
@SpringBootApplication
@ComponentScan(basePackages = {"com.bird.say.hi"})
@MapperScan(basePackages = {
	"com.bird.say.hi.user.mapper",
	"com.bird.say.hi.im.message.mapper",
	"com.bird.say.hi.im.chat.mapper",
	"com.bird.say.hi.im.group.mapper",
	"com.bird.say.hi.interaction.mapper"
})
@EnableDiscoveryClient
public class SayHiApplication {

	public static void main(String[] args) {
		SpringApplication.run(SayHiApplication.class, args);
	}

}
