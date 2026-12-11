# RabbitMQ 可靠消费：不丢、不重、不堵

## 三个环节，缺一不可

```mermaid
flowchart LR
    P["生产者"] -->|"1. confirm + return"| B["Broker（durable）"]
    B -->|"2. 投递"| C["消费者"]
    C -->|"3. 手动 ack + 幂等"| OK["处理成功"]
    C -->|"失败"| D["重试"]
    D -->|"超过次数"| DLQ["死信队列"]
```

1. **生产不丢**：publisher confirm + returns + 消息持久化；用 Outbox 避免「库写了、消息丢了」。
2. **存储不丢**：durable exchange/queue，高可靠场景用 quorum queue。
3. **消费不丢**：手动 ack、业务幂等、有界重试、死信兜底。

## 生产者：confirm + return

```java
rabbitTemplate.setMandatory(true);
CorrelationData data = new CorrelationData(messageId);
data.getFuture().whenComplete((confirm, ex) -> {
    if (ex != null || confirm == null || !confirm.isAck()) {
        outboxRepository.markFailed(messageId); // 交给补偿任务重发
    } else {
        outboxRepository.markSent(messageId);
    }
});
rabbitTemplate.convertAndSend("order.exchange", "order.created", payload, data);
```

## 消费者：手动 ack + 幂等

```java
@RabbitListener(queues = "order.queue", ackMode = "MANUAL")
public void onMessage(OrderMessage message, Channel channel,
                      @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
    try {
        // 幂等：同一个 messageId 只处理一次（唯一键或 Redis SETNX）
        if (!dedupRepository.markIfAbsent(message.messageId())) {
            channel.basicAck(tag, false);
            return;
        }
        orderService.handle(message);
        channel.basicAck(tag, false);
    } catch (Exception e) {
        // 不重回队列：否则毒消息会无限重投，堵死整个队列
        channel.basicNack(tag, false, false);
    }
}
```

## 死信队列

```java
@Bean
public Queue orderQueue() {
    return QueueBuilder.durable("order.queue")
            .deadLetterExchange("order.dlx")
            .deadLetterRoutingKey("order.dead")
            .build();
}
```

消费失败的消息进 DLQ，人工或定时任务重放，不阻塞正常消息。

## 常见坑

- **重复消费**：ack 前进程挂了，消息会重投 → 必须幂等。
- **无限重投**：`requeue=true` 会让毒消息反复入队 → 设 `default-requeue-rejected: false`。
- **prefetch 过大**：一个消费者吞下一堆消息却不 ack，其它消费者饿死。
- **确认了却没处理完**：先 ack 再处理 = 丢消息。

## 面试话术

「生产端 confirm + Outbox，存储端 durable/quorum，消费端手动 ack + 业务幂等 + 有界重试 + 死信兜底；重复投递靠唯一键去重。」
