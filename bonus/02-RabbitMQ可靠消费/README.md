# RabbitMQ 可靠消费可运行示例：不丢、不重、不堵

> 配套概念文档：[02-RabbitMQ可靠消费.md](../02-RabbitMQ可靠消费.md)

## 解决什么问题

消息队列的可靠性不是一句「消息不会丢」，而是三段都要成立：

1. **生产不丢**：publisher confirm + 持久化消息 + Outbox 补偿。
2. **存储不丢**：durable 队列，高可靠场景用 quorum queue。
3. **消费不丢/不重**：手动 ack + 幂等 + 有界重试 + 死信兜底。

这个模板分两部分：

- **默认运行**：不依赖 RabbitMQ，用最小 broker 模型演示「ack 前宕机 → 重投 → 幂等表兜住」
  和「毒消息重试到上限 → 死信，不堵队列」。
- **`--real`**：真实 RabbitMQ 客户端代码（声明 quorum 队列、confirm、手动 ack、死信），
  需要本机有 broker 才运行。

## 怎么跑（离线）

需要 JDK 17+：

```bash
cd bonus/02-RabbitMQ可靠消费/code
mvn -o -q compile
java -cp target/classes com.example.rabbitmq.RabbitMqDemo
```

离线编译只用本机 Maven 仓库缓存；运行模拟时不需要连接任何中间件。

## 实测输出

```text
== 1. 正常投递：业务成功后手动 ack ==
  发布 messageId=m1
  处理 messageId=m1：创建订单 1001
  ack 完成，unacked=0

== 2. 处理成功但 ack 前宕机：消息重投，幂等表兜住 ==
  发布 messageId=m2
  处理 messageId=m2：创建订单 1002
  业务已执行，但还没 ack 就断线了……
  第 2 次投递，同一 messageId=m2
  messageId=m2 命中幂等表，跳过业务
  幂等命中也要 ack，否则消息会一直重投

== 3. 毒消息：有界重试后进死信，不阻塞后面的消息 ==
  发布 messageId=p1
  发布 messageId=m3
  第 1 次处理 messageId=p1 失败：poison: 金额为空
  处理 messageId=m3：创建订单 1003
  第 2 次处理 messageId=p1 失败：poison: 金额为空
  第 3 次处理 messageId=p1 失败：poison: 金额为空
  已达 3 次上限，nack(requeue=false) -> 死信
  死信队列：[p1]
  正常消息 m3 没有被毒消息堵住，已处理完

== 4. 结果 ==
  已处理（幂等表）：[m1, m2, m3]
  死信：[p1]
  unacked 残留：0（应为 0）
```

## 关键代码解释

### 模拟部分（默认运行）

- `BrokerModel`：ready → unacked → ack 删除；连接断开时 unacked 全部回 ready，
  这正是重复消费的来源。
- `Delivery.attempt`：broker 记录的投递次数，超过上限就 `nack(requeue=false)` 进死信。
- `process`：先查幂等表，再执行业务。真实系统必须把「业务写入」和「去重记录」放在同一事务，
  否则业务成功、去重记录失败时仍会重复执行。
- 幂等命中也要 ack：否则消息永远留在 unacked，最后被反复重投。

### 真实客户端（`--real`）

- `channel.confirmSelect()` + `waitForConfirms`：确保 broker 已接收。
- `deliveryMode(2)` + durable/quorum 队列：消息和队列都持久化。
- `basicQos(10)`：限制在途消息，避免一个消费者吞太多。
- `basicConsume(..., false, ...)`：手动 ack。
- `basicNack(tag, false, false)`：失败不重回队列，交给死信。
- `x-dead-letter-exchange`：主队列声明死信路由。

## 接真实 RabbitMQ

本机已有 broker 时（或在 `docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management` 之后）：

```bash
mvn -o -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt
# Windows PowerShell
java -cp "target/classes;$(Get-Content target/cp.txt)" com.example.rabbitmq.RabbitMqDemo --real localhost
# bash
java -cp "target/classes:$(cat target/cp.txt)" com.example.rabbitmq.RabbitMqDemo --real localhost
```

管理台 `http://localhost:15672`（guest/guest）可以看队列、死信和消息堆积。

## 常见坑

- **先 ack 再处理**：进程挂了就真丢消息。
- **失败 requeue=true**：毒消息无限重投，堵死整个队列；要有重试上限 + 死信。
- **prefetch 过大**：一个消费者占住大量消息却不 ack，其它消费者饿死。
- **只做消费幂等、不做生产确认**：消息在到达 broker 前就丢了。
- **内存去重表**：重启就失效，生产要用数据库唯一键或 Redis。

## 面试怎么讲

「生产端 confirm + Outbox，存储端 durable/quorum，消费端手动 ack + 业务幂等 + 有界重试 + 死信兜底；
重复投递靠唯一键去重，毒消息不重回队列。」
