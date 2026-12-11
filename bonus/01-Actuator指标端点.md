# Actuator 指标端点：一行依赖换来可观测性

## 为什么

面试常问「线上出问题你怎么发现」。Actuator + Micrometer 是 Spring Boot 的标准答案，成本极低：加两个依赖、几行配置，就有健康检查、JVM/HTTP/数据库指标和 Prometheus 抓取端点。

## 依赖

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-registry-prometheus</artifactId>
</dependency>
```

## 配置

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus   # 只暴露需要的
  endpoint:
    health:
      show-details: when_authorized       # 别给匿名用户看细节
```

## 常用端点

| 端点 | 用途 |
| --- | --- |
| `/actuator/health` | 存活/就绪探针，容器编排靠它 |
| `/actuator/metrics` | 指标名列表 |
| `/actuator/prometheus` | Prometheus 抓取格式 |
| `/actuator/threaddump` | 线程快照（排查卡死） |

## 自定义业务指标

```java
@Component
@RequiredArgsConstructor
public class SettlementMetrics {

    private final MeterRegistry registry;

    /** 结算成功/失败计数 + 耗时分布。 */
    public void record(boolean success, long millis) {
        registry.counter("insurance_settlement_total",
                "result", success ? "success" : "failure").increment();
        registry.timer("insurance_settlement_duration_seconds")
                .record(Duration.ofMillis(millis));
    }
}
```

## 生产注意

- 只暴露需要的端点；`env`、`heapdump`、`beans` 必须鉴权或关闭。
- 指标标签要低基数：放 `status`、`endpoint`，**不要放 userId、patientId**。
- 告警基于症状（错误率、P95、队列深度），不是基于原因。

## 验收

```bash
curl -s localhost:8080/actuator/prometheus | grep insurance_settlement
```

## 面试话术

「用 Actuator + Micrometer 暴露健康和业务指标，Prometheus 抓取、Grafana 展示，告警按错误率和 P95 配，每个告警都有 runbook。」
