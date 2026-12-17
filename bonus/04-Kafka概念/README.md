# Kafka 概念可运行示例：分区、偏移、消费组与幂等

> 配套概念文档：[04-Kafka概念.md](../04-Kafka概念.md)

## 解决什么问题

Kafka 的概念（Partition、Offset、Consumer Group、Rebalance）只看文字很容易「好像懂了」，
一旦问「同一个组里两个消费者怎么分分区」「为什么消息会重复消费」就说不清。
这个模板用纯 JDK 写了一个最小模型，把这几件事跑出来，不需要 Kafka 集群。

## 怎么跑

需要 JDK 17+，没有任何第三方依赖：

```bash
cd bonus/04-Kafka概念/code
mvn -o -q compile
java -cp target/classes com.example.kafka.KafkaConceptsDemo
```

## 实测输出

```text
== 1. 生产：key 决定分区，分区内偏移递增 ==
  key=u1 value=下单 -> orders p1@0
  key=u2 value=下单 -> orders p2@0
  key=u1 value=支付 -> orders p1@1
  key=u3 value=下单 -> orders p0@0
  key=u1 value=发货 -> orders p1@2
  同一个 key（u1）落在同一分区，所以 u1 的三条消息顺序可保证；
  不同分区之间没有全局顺序。

== 2. 两个消费者组各自读全量：组间偏移互不影响 ==
  notify 读到 p0@0 下单
  notify 读到 p1@0 下单
  notify 读到 p1@1 支付
  notify 读到 p1@2 发货
  notify 读到 p2@0 下单
  audit 从偏移 0 重新读到了同样的 5 条（消息没被删除，可回放）

== 3. 扩容：notify 组加入第二个消费者，触发重平衡 ==
  notify-1 -> 分区 [0, 2]
  notify-2 -> 分区 [1]
  3 个分区分给 2 个消费者，多出来的消费者只能分到一部分；
  消费者数超过分区数时，多出的消费者会空闲。

== 4. at-least-once：处理完、提交前宕机，消息会重投 ==
  billing-1 处理 p0@0 下单（业务已执行）
  还没 commit 就宕机了……
  billing-2 从已提交偏移重新拉取，又拿到 p0@0 下单
  这就是 at-least-once：至少一次，意味着可能重复。

== 5. 幂等消费：重复投递，业务只执行一次 ==
  u3@下单：第一次见到，执行业务
  u3@下单：幂等表命中，跳过
  提交后 billing 组偏移：p0=1

== 6. 消费延迟（lag）= 分区末尾偏移 - 已提交偏移 ==
  p0: end=1 committed=1 lag=0
  p1: end=3 committed=0 lag=3
  p2: end=1 committed=0 lag=1
```

## 关键代码解释

| 模型里的类 | 对应 Kafka 概念 | 说明 |
| --- | --- | --- |
| `Partition` | Partition | 只追加日志，偏移就是下标 |
| `Topic.produce` | Producer | 按 `key.hashCode()` 选分区 |
| `ConsumerGroup.committed` | `__consumer_offsets` | 每个组、每个分区已提交的位置 |
| `ConsumerGroup.rebalance` | Rebalance | 成员增减后重新分配分区 |
| `Consumer.poll` | `poll()` | 从当前位置拉取，不删除消息 |
| `Consumer.commit` | `commitSync()` | 提交后才算消费成功 |

几个容易混淆的点：

- **偏移是消费者组自己的**：`notify` 和 `audit` 两个组各自从 0 开始读，互不影响。
- **消息不会因为被读走就删除**：所以可以回放，这是 Kafka 与普通队列最大的区别。
- **at-least-once 的来源**：先处理后提交，处理完但提交前宕机就会重读，
  因此消费端必须幂等（唯一键、去重表或 Redis SETNX）。
- **lag 是排障第一指标**：`end - committed` 持续上涨说明消费跟不上。

## 这个模型没有模拟什么

- 副本与 ISR：真实 Kafka 用 `acks=all` 等所有 ISR 确认，leader 挂了由副本接管。
- 完整的重平衡协议（Range / RoundRobin / Sticky、心跳、会话超时）。
- 日志保留与压缩（按时间/大小删除、compact）。
- 网络重试、事务与 exactly-once（`transactional.id` + `read_committed`）。

真实 Kafka 的部署与验证方式：本地用 KRaft 单节点容器起 broker，
`kafka-topics.sh --create` 建 topic，再用 `kafka-console-producer/consumer` 观察；
生产环境至少 3 个 broker、副本因子 3、`min.insync.replicas=2`、`acks=all`。

## 面试怎么讲

「Kafka 是分区提交日志：分区内有序、消费者组各自维护偏移。默认 at-least-once，
重复来自『处理成功但提交前失败』，所以消费端要幂等；要高吞吐就调大分区和批量，
要可靠就用 acks=all + 副本 + 手动提交。」
