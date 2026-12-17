package com.example.actuator;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

/**
 * 下单业务：**每次调用都同时记计数器和耗时分布**。
 *
 * 指标名用点号分层（orders.placed），Prometheus 导出时会变成下划线 + 单位后缀
 * （orders_placed_total、orders_place_duration_seconds）。
 * 标签只放低基数的维度（成功/失败），绝不放 orderId、userId。
 */
@Service
public class OrderService {

    private final Counter created;
    private final Counter failed;
    private final Timer timer;

    public OrderService(MeterRegistry registry) {
        this.created = Counter.builder("orders.placed")
                .description("创建订单次数")
                .tag("result", "success")
                .register(registry);
        this.failed = Counter.builder("orders.placed")
                .description("创建订单次数")
                .tag("result", "failure")
                .register(registry);
        this.timer = Timer.builder("orders.place.duration")
                .description("下单耗时")
                .publishPercentileHistogram()
                .register(registry);
    }

    /** 模拟一次下单；success=false 表示下游失败。 */
    public void place(boolean success) {
        timer.record(() -> {
            if (success) {
                created.increment();
            } else {
                failed.increment();
            }
        });
    }

    /** 演示用的固定耗时，避免自检输出里出现全 0 的分布。 */
    public void placeWithLatency(boolean success, Duration latency) {
        if (success) {
            created.increment();
        } else {
            failed.increment();
        }
        timer.record(latency.toNanos(), TimeUnit.NANOSECONDS);
    }
}
