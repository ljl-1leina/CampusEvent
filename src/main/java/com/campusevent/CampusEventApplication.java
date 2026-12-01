package com.campusevent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
@MapperScan("com.campusevent.mapper")
public class CampusEventApplication {

    /**
     * 业务时区固定为东八区，与 docker-compose 中 MySQL 的 --default-time-zone=+08:00 保持一致。
     */
    private static final String BUSINESS_TIMEZONE = "Asia/Shanghai";

    public static void main(String[] args) {
        // 必须在 Spring 启动前设置。
        // LocalDateTime.now() 取的是 JVM 默认时区，而 Linux 容器默认是 UTC：
        // 不设置的话，报名窗口判断会比实际时间早 8 小时（北京 22:12 时应用认为是 14:12），
        // 用户会看到「活动已上架但报名提示未开始」。
        // 同时数据库的 CURRENT_TIMESTAMP 走的是 MySQL 会话时区，两边必须一致，
        // 否则同一张表里会出现两个相差 8 小时的「现在」。
        TimeZone.setDefault(TimeZone.getTimeZone(BUSINESS_TIMEZONE));
        SpringApplication.run(CampusEventApplication.class, args);
    }
}
