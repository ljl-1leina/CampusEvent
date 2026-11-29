package com.campusevent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.campusevent.mapper")
public class CampusEventApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusEventApplication.class, args);
    }
}
