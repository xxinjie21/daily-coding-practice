package com.example.actuator;

import java.util.Arrays;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Actuator 最小示例：健康检查、内置指标、自定义业务指标。
 *
 * 默认常驻启动（端口 8080），用 curl 访问 /actuator/*；
 * 加 {@code --self-check} 时改用随机端口，跑一遍端点后自动退出，便于 CI 或本地验证。
 */
@SpringBootApplication
public class ActuatorDemoApplication {

    public static void main(String[] args) {
        boolean selfCheck = Arrays.asList(args).contains("--self-check");
        SpringApplication app = new SpringApplication(ActuatorDemoApplication.class);
        if (selfCheck) {
            // 端口 0 = 由操作系统分配，避免占用固定端口
            app.setDefaultProperties(Map.of("server.port", "0"));
        }
        ConfigurableApplicationContext context = app.run(args);
        if (selfCheck) {
            try (context) {
                SelfCheck.run(context);
            }
        }
    }
}
