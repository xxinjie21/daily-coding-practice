package com.example.vthread;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 虚拟线程 vs 平台线程：同样数量的 IO 阻塞任务，谁先跑完。
 *
 * 用 {@link Thread#sleep} 模拟一次 20ms 的下游调用（HTTP、数据库、文件 IO 都是这类
 * 「线程在等」的场景）。平台线程池只有 200 条线程，2000 个任务必须排队；虚拟线程
 * 每个任务一条，阻塞时让出载体线程，几乎全部同时在等。
 *
 * 运行：mvn -o -q compile 后
 * java -cp target/classes com.example.vthread.VirtualThreadBenchmark
 */
public final class VirtualThreadBenchmark {

    /** 任务总数：远大于平台线程池大小，才能看出排队效应。 */
    private static final int TASKS = 2_000;
    /** 平台线程池大小：接近常见 Web 容器的默认最大线程数。 */
    private static final int PLATFORM_POOL_SIZE = 200;
    /** 每个任务模拟的下游耗时。 */
    private static final int IO_MILLIS = 20;

    public static void main(String[] args) throws Exception {
        // 预热一轮，避免类加载和 JIT 把第一次测量拉长
        runPlatform(50, 1);
        runVirtual(50, 1);

        long platformMillis = runPlatform(TASKS, IO_MILLIS);
        long virtualMillis = runVirtual(TASKS, IO_MILLIS);

        System.out.printf("任务数 %d，每个任务模拟 IO %d ms%n", TASKS, IO_MILLIS);
        System.out.printf("平台线程池（%d 条线程，任务排队）: %d ms%n",
                PLATFORM_POOL_SIZE, platformMillis);
        System.out.printf("虚拟线程（每个任务一条）      : %d ms%n", virtualMillis);
        System.out.printf("加速比: %.1fx%n", (double) platformMillis / virtualMillis);
        System.out.println();
        System.out.println("结论：瓶颈是「线程在等 IO」而不是 CPU 时，虚拟线程让并发数不再受线程数限制；");
        System.out.println("纯 CPU 计算没有等待，虚拟线程不会更快，仍应用平台线程或并行流。");
    }

    private static long runPlatform(int tasks, int ioMillis) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(PLATFORM_POOL_SIZE);
        try {
            return timeTasks(tasks, ioMillis, pool);
        } finally {
            pool.shutdown();
        }
    }

    private static long runVirtual(int tasks, int ioMillis) throws InterruptedException {
        // 每个任务一条虚拟线程；它没有固定大小，也就没有「池大小 = 并发上限」这回事
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            return timeTasks(tasks, ioMillis, pool);
        }
    }

    /**
     * 提交 tasks 个任务并等到全部完成，返回耗时毫秒。
     *
     * 用 CountDownLatch 而不是 shutdown + awaitTermination，是为了让两种线程池
     * 走完全相同的计时逻辑。
     */
    private static long timeTasks(int tasks, int ioMillis, ExecutorService pool)
            throws InterruptedException {
        CountDownLatch done = new CountDownLatch(tasks);
        long start = System.nanoTime();
        for (int i = 0; i < tasks; i++) {
            pool.execute(() -> {
                try {
                    Thread.sleep(ioMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        done.await();
        return (System.nanoTime() - start) / 1_000_000;
    }

    private VirtualThreadBenchmark() {
    }
}
