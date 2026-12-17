# Actuator 指标端点可运行示例：健康检查 + 自定义指标

> 配套概念文档：[01-Actuator指标端点.md](../01-Actuator指标端点.md)

## 解决什么问题

线上出问题时，第一句话通常是「应用还活着吗、指标在哪看」。这个模板用最小的 Spring Boot
应用演示：

- `/actuator/health`：存活/就绪检查，容器编排和负载均衡靠它。
- `/actuator/metrics` 与 `/actuator/prometheus`：JVM、HTTP 和业务指标。
- 自定义业务指标：下单成功/失败计数、耗时分布。
- 自定义 `HealthIndicator`：把下游依赖纳入健康检查。

## 怎么跑

需要 JDK 17+ 和本机 Maven 仓库缓存：

```bash
cd bonus/01-Actuator指标端点/code
mvn -o -q compile
mvn -o -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt
# Windows PowerShell
java -cp "target/classes;$(Get-Content target/cp.txt)" com.example.actuator.ActuatorDemoApplication --self-check
# bash
java -cp "target/classes:$(cat target/cp.txt)" com.example.actuator.ActuatorDemoApplication --self-check
```

`--self-check` 会改用随机端口（`server.port=0`），通过 HTTP 请求自己的端点，
打印结果后自动退出，不占用固定端口，适合验证。

想手动观察端点就去掉 `--self-check`（默认 8080），再另开终端：

```bash
curl -s localhost:8080/actuator/health
curl -s localhost:8080/actuator/metrics/orders.placed
curl -s localhost:8080/actuator/prometheus | grep orders_
curl -X POST "localhost:8080/orders?success=false"
```

## 实测输出

```text
应用已启动，随机端口 55510

POST /orders?success=true  -> created
POST /orders?success=false -> failed

GET /actuator/health -> {"status":"UP"}
GET /actuator/info   -> {"app":{"name":"actuator-demo","description":"Actuator + Micrometer 最小示例"}}

Prometheus 输出（只保留 orders_ 指标）：
  orders_place_duration_seconds_count{application="actuator-demo"} 5
  orders_place_duration_seconds_sum{application="actuator-demo"} 0.1220188
  orders_place_duration_seconds_max{application="actuator-demo"} 0.08
  orders_placed_total{application="actuator-demo",result="failure"} 2.0
  orders_placed_total{application="actuator-demo",result="success"} 3.0
```

## 关键代码解释

- `pom.xml`：`spring-boot-starter-actuator` 提供端点与 Micrometer，
  `micrometer-registry-prometheus` 提供 Prometheus 文本格式。
- `application.yml`：只暴露 `health,info,metrics,prometheus`；`show-details: when_authorized`
  避免匿名用户看到内部细节；`management.metrics.tags.application` 给所有指标加统一标签。
- `OrderService`：用 `MeterRegistry` 注册两个计数器（同一指标名、不同 `result` 标签）
  和一个带直方图的 `Timer`。标签只放低基数维度，绝不放 `orderId`、`userId`。
- `OrderQueueHealthIndicator`：自定义健康检查的扩展点；真实实现要短超时，不能反过来拖垮应用。
- `SelfCheck`：通过 HTTP 验证 Controller 与 Actuator 端点，而不是直接调 Service。

## 生产注意

- 只暴露必要端点；`env`、`heapdump`、`beans` 必须鉴权或关闭。
- 管理端口与业务端口分开（`management.server.port`），Actuator 不对外网开放。
- 告警基于症状（错误率、P95、队列深度），不是基于原因（CPU 高）。
- 指标基数要可控：标签值种类越多，Prometheus 存储越大。

## 面试怎么讲

「用 Actuator + Micrometer 暴露健康和业务指标，Prometheus 抓取、Grafana 展示；
告警按错误率和 P95 配，每个告警都有 runbook；端点只在内网、只暴露需要的。」
