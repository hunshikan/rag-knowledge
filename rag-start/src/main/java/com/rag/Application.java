package com.rag;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 启动类
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@EnableScheduling
@SpringBootApplication
@MapperScan("com.rag.**.mapper")
public class Application {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(Application.class);
        application.run(args);
        log.info("服务启动成功");
    }

}
