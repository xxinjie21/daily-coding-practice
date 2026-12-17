package com.example.rabbitmq;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 * 可靠投递的最小模型：**手动 ack、失败重投、幂等消费、死信兜底**。
 *
 * 这不是 RabbitMQ 的实现，只模拟 broker 对一条消息的投递/确认语义：
 * 消息被投递后进入 unacked，ack 才删除；连接断开时 unacked 全部重回 ready。
 * 因此可以离线演示「处理成功但 ack 前宕机 → 重复投递 → 幂等表兜住」和
 * 「毒消息重试有上限 → 进死信，不堵住队列」。
 */
final class ReliableDeliverySimulation {

    /** 最多投递几次，超过就进死信。 */
    private static final int MAX_ATTEMPTS = 3;

    void run() {
        BrokerModel broker = new BrokerModel();
        // 模拟消费端的去重表：真实系统里是数据库唯一键或 Redis SETNX
        Set<String> processedIds = new HashSet<>();

        section("1. 正常投递：业务成功后手动 ack");
        broker.publish("m1", "创建订单 1001");
        Delivery m1 = broker.deliver();
        process(m1, processedIds);
        broker.ack(m1);
        System.out.println("  ack 完成，unacked=" + broker.unackedSize());

        section("2. 处理成功但 ack 前宕机：消息重投，幂等表兜住");
        broker.publish("m2", "创建订单 1002");
        Delivery first = broker.deliver();
        process(first, processedIds);
        System.out.println("  业务已执行，但还没 ack 就断线了……");
        broker.requeueUnacked();

        Delivery again = broker.deliver();
        System.out.printf("  第 %d 次投递，同一 messageId=%s%n", again.attempt(), again.messageId());
        process(again, processedIds);
        broker.ack(again);
        System.out.println("  幂等命中也要 ack，否则消息会一直重投");

        section("3. 毒消息：有界重试后进死信，不阻塞后面的消息");
        broker.publish("p1", "poison: 金额为空");
        broker.publish("m3", "创建订单 1003");
        while (true) {
            Delivery poison = broker.deliver();
            if (poison == null) {
                break;
            }
            boolean ok = process(poison, processedIds);
            if (ok) {
                broker.ack(poison);
            } else if (poison.attempt() >= MAX_ATTEMPTS) {
                broker.deadLetter(poison);
                System.out.printf("  已达 %d 次上限，nack(requeue=false) -> 死信%n",
                        MAX_ATTEMPTS);
            } else {
                // 真实系统里通常延迟重试；这里直接重入 ready 队列
                broker.requeue(poison);
            }
        }
        System.out.println("  死信队列：" + broker.deadLetters());
        System.out.println("  正常消息 m3 没有被毒消息堵住，已处理完");

        section("4. 结果");
        System.out.println("  已处理（幂等表）：" + processedIds);
        System.out.println("  死信：" + broker.deadLetters());
        System.out.println("  unacked 残留：" + broker.unackedSize() + "（应为 0）");
    }

    /**
     * 模拟业务处理，返回是否成功。
     *
     * 先查幂等表再执行业务：真实系统要把「业务写入」和「去重记录」放进同一个事务，
     * 否则业务成功、去重记录失败时仍会重复执行。
     */
    private static boolean process(Delivery delivery, Set<String> processedIds) {
        if (processedIds.contains(delivery.messageId())) {
            System.out.printf("  messageId=%s 命中幂等表，跳过业务%n", delivery.messageId());
            return true;
        }
        if (delivery.payload().startsWith("poison")) {
            System.out.printf("  第 %d 次处理 messageId=%s 失败：%s%n",
                    delivery.attempt(), delivery.messageId(), delivery.payload());
            return false;
        }
        processedIds.add(delivery.messageId());
        System.out.printf("  处理 messageId=%s：%s%n", delivery.messageId(), delivery.payload());
        return true;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("== " + title + " ==");
    }

    /** 一条待投递消息；attempt 是 broker 记录的投递次数。 */
    record Delivery(String messageId, String payload, int attempt) {
    }

    /** broker 的最小状态机：ready -> unacked ->（ack 删除 / 重回 ready / 死信）。 */
    static final class BrokerModel {
        private final Deque<Delivery> ready = new ArrayDeque<>();
        private final Deque<Delivery> unacked = new ArrayDeque<>();
        private final Deque<Delivery> dead = new ArrayDeque<>();

        void publish(String messageId, String payload) {
            ready.add(new Delivery(messageId, payload, 0));
            System.out.printf("  发布 messageId=%s%n", messageId);
        }

        Delivery deliver() {
            Delivery next = ready.poll();
            if (next == null) {
                return null;
            }
            Delivery inFlight = new Delivery(next.messageId(), next.payload(), next.attempt() + 1);
            unacked.add(inFlight);
            return inFlight;
        }

        void ack(Delivery delivery) {
            unacked.remove(delivery);
        }

        /** nack(requeue=true)：重新入队，投递次数保留。 */
        void requeue(Delivery delivery) {
            unacked.remove(delivery);
            ready.add(delivery);
        }

        /** 连接断开：所有未确认消息重回队列，这就是重复消费的来源。 */
        void requeueUnacked() {
            ready.addAll(unacked);
            unacked.clear();
        }

        void deadLetter(Delivery delivery) {
            unacked.remove(delivery);
            dead.add(delivery);
        }

        int unackedSize() {
            return unacked.size();
        }

        String deadLetters() {
            return dead.stream().map(Delivery::messageId).toList().toString();
        }
    }
}
