package com.example.rabbitmq;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 真实 RabbitMQ 客户端：**持久化消息 + publisher confirm + 手动 ack + 幂等 + 死信**。
 *
 * 需要本机可用的 RabbitMQ（默认 localhost:5672，guest/guest），模板默认不运行它。
 * 去重表用内存 Set 只是为了演示；生产环境必须换成数据库唯一键或 Redis。
 */
final class RealRabbitClient {

    private static final String QUEUE = "order.queue";
    private static final String DEAD_LETTER_EXCHANGE = "order.dlx";
    private static final String DEAD_LETTER_QUEUE = "order.dlq";

    static void run(String host) throws Exception {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(host);
        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {

            // 1. 声明死信交换机和死信队列，主队列通过参数把失败消息路由过去
            channel.exchangeDeclare(DEAD_LETTER_EXCHANGE, BuiltinExchangeType.DIRECT, true);
            channel.queueDeclare(DEAD_LETTER_QUEUE, true, false, false, null);
            channel.queueBind(DEAD_LETTER_QUEUE, DEAD_LETTER_EXCHANGE, "order.dead");
            // quorum queue 基于 Raft，比经典镜像队列更可靠；需要 3.8+
            channel.queueDeclare(QUEUE, true, false, false, Map.of(
                    "x-queue-type", "quorum",
                    "x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
                    "x-dead-letter-routing-key", "order.dead"));

            // 2. 生产端：开启 confirm，持久化消息，等 broker 确认
            channel.confirmSelect();
            AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder()
                    .deliveryMode(2) // 2 = persistent
                    .messageId("order-1001")
                    .contentType("application/json")
                    .build();
            channel.basicPublish("", QUEUE, properties,
                    "{\"orderId\":1001}".getBytes(StandardCharsets.UTF_8));
            if (!channel.waitForConfirms(5_000)) {
                throw new IllegalStateException("broker 未确认，消息可能没落盘");
            }
            System.out.println("已发送并确认：" + properties.getMessageId());

            // 3. 消费端：手动 ack，prefetch 限制在途数量，重复消息直接 ack
            Set<String> processed = new HashSet<>();
            channel.basicQos(10);
            channel.basicConsume(QUEUE, false, (tag, delivery) -> {
                String messageId = delivery.getProperties().getMessageId();
                try {
                    if (processed.add(messageId)) {
                        System.out.println("处理业务：" + new String(delivery.getBody(),
                                StandardCharsets.UTF_8));
                    } else {
                        System.out.println("重复消息，跳过业务：" + messageId);
                    }
                    channel.basicAck(delivery.getEnvelope().getDeliveryTag(), false);
                } catch (Exception e) {
                    // requeue=false：毒消息走死信，避免无限重投堵住队列
                    channel.basicNack(delivery.getEnvelope().getDeliveryTag(), false, false);
                }
            }, tag -> System.out.println("消费被取消：" + tag));

            Thread.sleep(2_000); // 留时间给回调，真实应用会常驻
        }
    }

    private RealRabbitClient() {
    }
}
