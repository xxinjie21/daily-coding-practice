package com.example.actuator;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * 自定义健康检查：把「下单依赖是否可用」纳入 /actuator/health。
 *
 * 这里用固定值演示接口形状；真实实现应查数据库连接、下游 HTTP 探活或队列深度，
 * 并且要短超时，健康检查本身不能拖垮应用。
 */
@Component
public class OrderQueueHealthIndicator implements HealthIndicator {

    @Override
    public Health health() {
        int queueDepth = 3;
        return Health.up()
                .withDetail("queue", "order.queue")
                .withDetail("depth", queueDepth)
                .build();
    }
}
