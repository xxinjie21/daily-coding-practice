package com.example.actuator;

import java.time.Duration;

import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.client.RestClient;

/**
 * 一次性自检：启动后打自己的 HTTP 端点，打印 health/info 和 Prometheus 指标后返回。
 *
 * 用 HTTP 而不是直接调 Service，是为了连 Controller、Actuator 端点、指标导出一起验证。
 */
final class SelfCheck {

    private static final RestClient CLIENT = RestClient.create();

    static void run(ConfigurableApplicationContext context) {
        int port = ((WebServerApplicationContext) context).getWebServer().getPort();
        String baseUrl = "http://127.0.0.1:" + port;
        System.out.println("应用已启动，随机端口 " + port);

        OrderService orderService = context.getBean(OrderService.class);
        orderService.placeWithLatency(true, Duration.ofMillis(12));
        orderService.placeWithLatency(true, Duration.ofMillis(30));
        orderService.placeWithLatency(false, Duration.ofMillis(80));

        System.out.println();
        System.out.println("POST /orders?success=true  -> "
                + CLIENT.post().uri(baseUrl + "/orders?success=true")
                        .retrieve().body(String.class));
        System.out.println("POST /orders?success=false -> "
                + CLIENT.post().uri(baseUrl + "/orders?success=false")
                        .retrieve().body(String.class));

        System.out.println();
        System.out.println("GET /actuator/health -> "
                + CLIENT.get().uri(baseUrl + "/actuator/health")
                        .retrieve().body(String.class));
        System.out.println("GET /actuator/info   -> "
                + CLIENT.get().uri(baseUrl + "/actuator/info")
                        .retrieve().body(String.class));

        String prometheus = CLIENT.get().uri(baseUrl + "/actuator/prometheus")
                .retrieve().body(String.class);
        System.out.println();
        System.out.println("Prometheus 输出（只保留 orders_ 指标）：");
        prometheus.lines()
                .filter(line -> line.startsWith("orders_")
                        && !line.contains("_bucket")
                        && !line.contains("quantile"))
                .forEach(line -> System.out.println("  " + line));
    }

    private SelfCheck() {
    }
}
