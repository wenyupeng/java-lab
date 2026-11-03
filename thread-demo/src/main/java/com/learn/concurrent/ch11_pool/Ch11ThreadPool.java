package com.learn.concurrent.ch11_pool;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 第 11 章 线程池：把“创建线程”这件事管起来。
 *
 * <p>学习目标：
 * <ol>
 *   <li>背出 ThreadPoolExecutor 的七个参数，并画出任务流转图；</li>
 *   <li>亲手触发四种拒绝策略，知道各自的后果；</li>
 *   <li>知道 Executors 的工厂方法有哪些坑；</li>
 *   <li>会优雅关闭线程池。</li>
 * </ol>
 */
public final class Ch11ThreadPool {

    private Ch11ThreadPool() {
    }

    public static void run() {
        Console.chapter(11, "线程池 —— 七个参数、四种拒绝策略与优雅关闭");

        why();
        params();
        flow();
        rejectPolicies();
        factoryTraps();
        shutdown();
        naming();
        sizing();
    }

    private static void why() {
        Console.section("11.1 为什么不能自己 new Thread");

        Console.table(
                new String[]{"问题", "自己 new", "线程池"},
                List.of(
                        new String[]{"创建成本", "每次都要向 OS 申请，约 1MB 栈", "复用已有线程"},
                        new String[]{"数量失控", "高并发下瞬间几千个线程", "上限可控"},
                        new String[]{"管理", "无法统一命名、监控、拒绝", "集中配置"},
                        new String[]{"生命周期", "跑完就销毁，无法复用", "核心线程常驻"}
                ));
    }

    private static void params() {
        Console.section("11.2 七个参数");

        Console.table(
                new String[]{"参数", "含义", "常见坑"},
                List.of(
                        new String[]{"corePoolSize", "常驻核心线程数", "设 0 时任务可能排队而不是立刻执行"},
                        new String[]{"maximumPoolSize", "最大线程数", "配无界队列时这个参数无效"},
                        new String[]{"keepAliveTime", "非核心线程空闲存活时间", "核心线程默认不回收"},
                        new String[]{"unit", "时间单位", "-"},
                        new String[]{"workQueue", "任务队列", "用无界队列会 OOM"},
                        new String[]{"threadFactory", "线程工厂", "不命名等于放弃排查能力"},
                        new String[]{"handler", "拒绝策略", "默认 AbortPolicy 会抛异常"}
                ));

        Console.note(
                "任务提交后的顺序：核心线程 -> 队列 -> 扩容到 max -> 拒绝。",
                "注意“先排队、后扩容”这个反直觉的顺序：只有队列满了，才会创建超过 core 的线程。");
    }

    private static void flow() {
        Console.section("11.3 实测任务流转：2 核心 / 队列 2 / 最大 4，提交 8 个任务");

        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger rejected = new AtomicInteger();
        AtomicInteger accepted = new AtomicInteger();

        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 4, 60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(2),
                Threads.factory("ch11-flow"),
                new ThreadPoolExecutor.AbortPolicy());

        try {
            for (int i = 0; i < 8; i++) {
                try {
                    pool.execute(() -> {
                        await(release);
                    });
                    accepted.incrementAndGet();
                } catch (RejectedExecutionException e) {
                    rejected.incrementAndGet();
                }
            }

            int poolSize = pool.getPoolSize();
            int queued = pool.getQueue().size();

            Console.out("提交 8 个任务", "接受 " + accepted.get() + " / 拒绝 " + rejected.get());
            Console.out("poolSize（实际线程数）", poolSize);
            Console.out("queue.size（排队数）", queued);

            release.countDown();
            pool.shutdown();
            boolean terminated = pool.awaitTermination(5, TimeUnit.SECONDS);
            Console.out("优雅关闭完成", terminated);

            Check.eq("接受 6 个", 6, accepted.get());
            Check.eq("拒绝 2 个", 2, rejected.get());
            Check.eq("线程数扩到 max=4", 4, poolSize);
            Check.eq("队列塞满 2 个", 2, queued);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    private static void rejectPolicies() {
        Console.section("11.4 四种拒绝策略");

        List<String[]> rows = new ArrayList<>();
        rows.add(runPolicy("AbortPolicy", new ThreadPoolExecutor.AbortPolicy()));
        rows.add(runPolicy("CallerRunsPolicy", new ThreadPoolExecutor.CallerRunsPolicy()));
        rows.add(runPolicy("DiscardPolicy", new ThreadPoolExecutor.DiscardPolicy()));
        rows.add(runPolicy("DiscardOldestPolicy", new ThreadPoolExecutor.DiscardOldestPolicy()));

        Console.table(new String[]{"策略", "第三个任务的下场", "是否抛异常"}, rows);

        Console.note(
                "AbortPolicy（默认）：抛 RejectedExecutionException，调用方必须处理。",
                "CallerRunsPolicy：让提交任务的线程自己跑 —— 天然的背压，但会阻塞调用方。",
                "DiscardPolicy：静默丢弃，最危险（任务凭空消失，没有任何日志）。",
                "DiscardOldestPolicy：丢掉队首最老的任务，容易丢关键任务。");

        Check.isTrue("四种策略都观察到了", rows.size() == 4);
    }

    /** 用固定配置触发某一种拒绝策略，返回一行观察结果 */
    private static String[] runPolicy(String name, java.util.concurrent.RejectedExecutionHandler handler) {
        CountDownLatch running = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<String> thirdWhere = new AtomicReference<>("（未执行）");

        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1),
                Threads.factory("ch11-" + name),
                handler);

        try {
            pool.execute(() -> {
                running.countDown();
                await(release);
            });
            await(running);

            pool.execute(() -> {
                // 第二个任务：占满队列
            });

            String thrown = "否";
            try {
                pool.execute(() -> thirdWhere.set("执行于 " + Thread.currentThread().getName()));
            } catch (RejectedExecutionException e) {
                thrown = "是";
            }

            release.countDown();
            pool.shutdown();
            pool.awaitTermination(2, TimeUnit.SECONDS);

            return new String[]{name, thirdWhere.get(), thrown};
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new String[]{name, "中断", "?"};
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    private static void factoryTraps() {
        Console.section("11.5 Executors 工厂方法的陷阱");

        Console.table(
                new String[]{"工厂方法", "实际配置", "风险"},
                List.of(
                        new String[]{"newFixedThreadPool(n)", "队列是 LinkedBlockingQueue（无界）", "任务堆积 -> OOM"},
                        new String[]{"newCachedThreadPool()", "max = Integer.MAX_VALUE", "流量峰值创建海量线程 -> OOM"},
                        new String[]{"newSingleThreadExecutor()", "单线程 + 无界队列", "一个任务卡死，全部排队"},
                        new String[]{"newScheduledThreadPool(n)", "无界延迟队列", "堆积 -> OOM"}
                ));

        Console.warn("阿里规约明确禁止用 Executors 创建线程池，要求手动 new ThreadPoolExecutor。");
        Console.note(
                "核心原因：这些工厂方法都用了无界队列或无限线程数，把“排队/扩容”这两个风险藏了起来。",
                "手动创建时，queue 的容量和 max 的值是你自己选的，出问题也知道去哪看。");

        Console.out("LinkedBlockingQueue 默认容量", new LinkedBlockingQueue<>().remainingCapacity());
        Check.isTrue("默认队列几乎无界", new LinkedBlockingQueue<>().remainingCapacity() > 1_000_000);
    }

    private static void shutdown() {
        Console.section("11.6 优雅关闭：shutdown vs shutdownNow");

        AtomicInteger completed = new AtomicInteger();
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 2, 0, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(),
                Threads.factory("ch11-shutdown"));

        for (int i = 0; i < 5; i++) {
            pool.execute(() -> {
                Threads.sleep(50);
                completed.incrementAndGet();
            });
        }

        pool.shutdown();          // 不再接新任务，已提交的继续执行
        Console.out("shutdown() 后 isShutdown", pool.isShutdown());

        boolean terminated = false;
        try {
            terminated = pool.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        Console.out("等待终止成功", terminated);
        Console.out("已完成任务数", completed.get());

        Console.note(
                "shutdown()：不再接收新任务，队列里的任务继续跑完 —— 优雅。",
                "shutdownNow()：中断所有线程，返回还没开始的任务列表 —— 粗暴，但用于快速停机。");
        Console.point("标准姿势：shutdown() -> awaitTermination(超时) -> 失败再 shutdownNow()。");

        Check.eq("5 个任务都执行完", 5, completed.get());
        Check.isTrue("线程池已终止", terminated);
    }

    private static void naming() {
        Console.section("11.7 线程工厂：给线程起名字");

        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 2, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(10),
                Threads.factory("order-worker"),
                new ThreadPoolExecutor.AbortPolicy());

        AtomicReference<String> threadName = new AtomicReference<>();
        pool.execute(() -> threadName.set(Thread.currentThread().getName()));
        pool.shutdown();
        try {
            pool.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        Console.out("任务实际跑在", threadName.get());
        Console.note(
                "线程转储里看到 order-worker-3，就能直接定位到业务；",
                "看到 pool-1-thread-3，只能猜。生产环境还要在建线程时设置 UncaughtExceptionHandler。");

        Check.isTrue("线程名带业务前缀", threadName.get() != null && threadName.get().startsWith("order-worker"));
    }

    private static void sizing() {
        Console.section("11.8 线程池大小怎么定");

        Console.note(
                "CPU 密集型：N + 1（N = 核数），再多只会增加上下文切换。",
                "IO 密集型：N × (1 + 等待时间 / 计算时间)。",
                "例：8 核，任务 90% 时间在等数据库 -> 8 × (1 + 9) = 80 左右。");
        Console.warn("这些只是起点。真实值要靠压测，并且要配合限流和超时，而不是无限加线程。");

        int cores = Runtime.getRuntime().availableProcessors();
        Console.table(
                new String[]{"类型", "公式", "本机建议值"},
                List.of(
                        new String[]{"CPU 密集", "N + 1", String.valueOf(cores + 1)},
                        new String[]{"IO 密集（9:1）", "N × 10", String.valueOf(cores * 10)},
                        new String[]{"混合", "拆成两个池", "分别按上面算"}
                ));
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
