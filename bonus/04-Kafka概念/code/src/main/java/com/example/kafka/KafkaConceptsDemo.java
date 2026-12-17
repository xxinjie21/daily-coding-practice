package com.example.kafka;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Kafka 核心概念的可运行模型：**分区、偏移、消费者组、提交与重复消费**。
 *
 * 不连接真实 Kafka，也不模拟网络与副本，只实现理解语义所需的最小行为：
 * 消息按 key 进分区、分区内只追加、消费者组各自记录已提交偏移、重平衡后重新分配分区。
 * 这样在没有 Kafka 环境时也能把 at-least-once 与幂等消费跑出来。
 *
 * 运行：mvn -o -q compile 后
 * java -cp target/classes com.example.kafka.KafkaConceptsDemo
 */
public final class KafkaConceptsDemo {

    /** 一条消息：key 决定分区，value 是业务内容。 */
    record Message(String key, String value) {
    }

    /** 消费到的一条记录：来自哪个分区、哪个偏移、内容是什么。 */
    record ConsumedRecord(int partition, long offset, Message message) {
    }

    /** 生产结果：Kafka 返回给生产者的分区与偏移。 */
    record RecordMetadata(int partition, long offset) {
    }

    /** 一个分区就是一份只追加日志，偏移就是下标。 */
    static final class Partition {
        private final int index;
        private final List<Message> log = new ArrayList<>();

        Partition(int index) {
            this.index = index;
        }

        int append(Message message) {
            log.add(message);
            return log.size() - 1;
        }

        Message read(long offset) {
            return log.get((int) offset);
        }

        int endOffset() {
            return log.size();
        }

        int index() {
            return index;
        }
    }

    /** Topic 由若干分区组成；同一个 key 永远进同一个分区，所以分区内顺序有保证。 */
    static final class Topic {
        private final String name;
        private final List<Partition> partitions = new ArrayList<>();

        Topic(String name, int partitionCount) {
            this.name = name;
            for (int i = 0; i < partitionCount; i++) {
                partitions.add(new Partition(i));
            }
        }

        RecordMetadata produce(String key, String value) {
            int partition = Math.floorMod(key.hashCode(), partitions.size());
            int offset = partitions.get(partition).append(new Message(key, value));
            return new RecordMetadata(partition, offset);
        }

        int partitionCount() {
            return partitions.size();
        }

        Partition partition(int index) {
            return partitions.get(index);
        }

        String name() {
            return name;
        }
    }

    /**
     * 消费者组：一组消费者共享已提交偏移，一个分区同时只分给组内一个成员。
     *
     * 真实 Kafka 用 Range / RoundRobin / Sticky 等分配策略；这里用最简单的轮询，
     * 只为演示「成员变化会触发重平衡」。
     */
    static final class ConsumerGroup {
        private final String name;
        private final int partitionCount;
        private final Map<Integer, Long> committed = new HashMap<>();
        private final List<String> members = new ArrayList<>();
        private final Map<String, List<Integer>> assignment = new LinkedHashMap<>();

        ConsumerGroup(String name, int partitionCount) {
            this.name = name;
            this.partitionCount = partitionCount;
        }

        void join(String member) {
            members.add(member);
            rebalance();
        }

        void leave(String member) {
            members.remove(member);
            rebalance();
        }

        private void rebalance() {
            assignment.clear();
            // 最后一个成员也退出时组为空，已提交偏移保留，等待新成员从该偏移继续
            if (members.isEmpty()) {
                return;
            }
            for (int partition = 0; partition < partitionCount; partition++) {
                String owner = members.get(partition % members.size());
                assignment.computeIfAbsent(owner, key -> new ArrayList<>()).add(partition);
            }
        }

        long committed(int partition) {
            return committed.getOrDefault(partition, 0L);
        }

        void commit(int partition, long offset) {
            committed.put(partition, offset);
        }

        Map<String, List<Integer>> assignment() {
            return assignment;
        }

        String name() {
            return name;
        }
    }

    /** 消费者：记住本次会话的读取位置，提交时把位置写回组。 */
    static final class Consumer {
        private final String name;
        private final Topic topic;
        private final ConsumerGroup group;
        private final Map<Integer, Long> position = new HashMap<>();

        Consumer(String name, Topic topic, ConsumerGroup group) {
            this.name = name;
            this.topic = topic;
            this.group = group;
        }

        /** 从分到的每个分区按当前位置拉取，最多 max 条。 */
        List<ConsumedRecord> poll(int max) {
            List<ConsumedRecord> records = new ArrayList<>();
            for (int partition : group.assignment().getOrDefault(name, List.of())) {
                long offset = position.computeIfAbsent(partition, group::committed);
                Partition log = topic.partition(partition);
                while (records.size() < max && offset < log.endOffset()) {
                    records.add(new ConsumedRecord(partition, offset, log.read(offset)));
                    offset++;
                }
                position.put(partition, offset);
            }
            return records;
        }

        /** 提交当前读取位置；没提交就宕机，下次会从旧位置重读。 */
        void commit() {
            position.forEach(group::commit);
        }

        String name() {
            return name;
        }
    }

    public static void main(String[] args) {
        Topic orders = new Topic("orders", 3);

        section("1. 生产：key 决定分区，分区内偏移递增");
        produce(orders, "u1", "下单");
        produce(orders, "u2", "下单");
        produce(orders, "u1", "支付");
        produce(orders, "u3", "下单");
        produce(orders, "u1", "发货");
        System.out.println("  同一个 key（u1）落在同一分区，所以 u1 的三条消息顺序可保证；");
        System.out.println("  不同分区之间没有全局顺序。");

        section("2. 两个消费者组各自读全量：组间偏移互不影响");
        ConsumerGroup notifyGroup = new ConsumerGroup("notify", orders.partitionCount());
        notifyGroup.join("notify-1");
        Consumer notifyConsumer = new Consumer("notify-1", orders, notifyGroup);
        List<ConsumedRecord> notified = notifyConsumer.poll(100);
        notified.forEach(record -> System.out.printf("  notify 读到 p%d@%d %s%n",
                record.partition(), record.offset(), record.message().value()));
        notifyConsumer.commit();

        ConsumerGroup auditGroup = new ConsumerGroup("audit", orders.partitionCount());
        auditGroup.join("audit-1");
        Consumer auditConsumer = new Consumer("audit-1", orders, auditGroup);
        List<ConsumedRecord> audited = auditConsumer.poll(100);
        System.out.printf("  audit 从偏移 0 重新读到了同样的 %d 条（消息没被删除，可回放）%n",
                audited.size());
        auditConsumer.commit();

        section("3. 扩容：notify 组加入第二个消费者，触发重平衡");
        notifyGroup.join("notify-2");
        notifyGroup.assignment().forEach((member, partitions) ->
                System.out.printf("  %s -> 分区 %s%n", member, partitions));
        System.out.println("  3 个分区分给 2 个消费者，多出来的消费者只能分到一部分；");
        System.out.println("  消费者数超过分区数时，多出的消费者会空闲。");

        section("4. at-least-once：处理完、提交前宕机，消息会重投");
        ConsumerGroup billingGroup = new ConsumerGroup("billing", orders.partitionCount());
        billingGroup.join("billing-1");
        Consumer billing1 = new Consumer("billing-1", orders, billingGroup);
        List<ConsumedRecord> firstBatch = billing1.poll(1);
        ConsumedRecord first = firstBatch.get(0);
        System.out.printf("  billing-1 处理 p%d@%d %s（业务已执行）%n",
                first.partition(), first.offset(), first.message().value());
        System.out.println("  还没 commit 就宕机了……");
        billingGroup.leave("billing-1");

        billingGroup.join("billing-2");
        Consumer billing2 = new Consumer("billing-2", orders, billingGroup);
        List<ConsumedRecord> redelivered = billing2.poll(1);
        ConsumedRecord again = redelivered.get(0);
        System.out.printf("  billing-2 从已提交偏移重新拉取，又拿到 p%d@%d %s%n",
                again.partition(), again.offset(), again.message().value());
        System.out.println("  这就是 at-least-once：至少一次，意味着可能重复。");

        section("5. 幂等消费：重复投递，业务只执行一次");
        Set<String> processed = new HashSet<>();
        for (ConsumedRecord record : List.of(first, again)) {
            String businessKey = record.message().key() + "@" + record.message().value();
            if (processed.add(businessKey)) {
                System.out.printf("  %s：第一次见到，执行业务%n", businessKey);
            } else {
                System.out.printf("  %s：幂等表命中，跳过%n", businessKey);
            }
        }
        billing2.commit();
        System.out.printf("  提交后 billing 组偏移：p%d=%d%n",
                again.partition(), billingGroup.committed(again.partition()));

        section("6. 消费延迟（lag）= 分区末尾偏移 - 已提交偏移");
        for (int partition = 0; partition < orders.partitionCount(); partition++) {
            long end = orders.partition(partition).endOffset();
            long committed = billingGroup.committed(partition);
            System.out.printf("  p%d: end=%d committed=%d lag=%d%n",
                    partition, end, committed, end - committed);
        }
    }

    private static void produce(Topic topic, String key, String value) {
        RecordMetadata metadata = topic.produce(key, value);
        System.out.printf("  key=%s value=%s -> %s p%d@%d%n",
                key, value, topic.name(), metadata.partition(), metadata.offset());
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("== " + title + " ==");
    }

    private KafkaConceptsDemo() {
    }
}
