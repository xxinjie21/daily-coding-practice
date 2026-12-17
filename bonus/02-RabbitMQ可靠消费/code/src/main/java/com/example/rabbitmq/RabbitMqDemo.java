package com.example.rabbitmq;

/**
 * 入口：默认跑不依赖中间件的可靠投递模拟，加 {@code --real} 才连真实 RabbitMQ。
 *
 * 运行：mvn -o -q compile 后
 * java -cp target/classes com.example.rabbitmq.RabbitMqDemo
 * java -cp target/classes com.example.rabbitmq.RabbitMqDemo --real localhost
 */
public final class RabbitMqDemo {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--real".equals(args[0])) {
            RealRabbitClient.run(args.length > 1 ? args[1] : "localhost");
            return;
        }
        new ReliableDeliverySimulation().run();
    }

    private RabbitMqDemo() {
    }
}
