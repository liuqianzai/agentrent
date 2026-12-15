package com.agentrent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * AgentRent 智能体租赁与定制交易平台后端启动类
 */
@EnableScheduling
@SpringBootApplication
@MapperScan("com.agentrent.**.mapper")
public class AgentRentApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentRentApplication.class, args);
    }
}
