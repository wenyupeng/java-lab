package com.learn.concurrent.ch13_virtual;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 第 13 章 虚拟线程（JDK 21 正式）：用一万个线程写阻塞代码。
 *
 * <p>学习目标：
 * <ol>
 *   <li>理解虚拟线程是“JVM 调度的轻量线程”，不是 OS 线程；</li>
 *   <li>会用 Thread.ofVirtual() 和 newVirtualThreadPerTaskExecutor；</li>
 *   <li>亲眼看到一万个线程只花几百毫秒；</li>
 *   <li>知道它的适用场景，以及 pinning、ThreadLocal 这些坑。</li>
 * </ol>
 */
public final class Ch13Virtual {

    private Ch13Virtual() {
    }

    public static void run() {
        Console.chapter(13, "虚拟线程 —— 让阻塞式代码重新变得划算");

        concept();
        create();
        scale();
        compareWithPlatform();
        pinning();
        cautions();
        summary();
    }

    private static void concept() {
        Console.section("13.1 虚拟线程是什么");

        Console.note(
                "平台线程 = 1:1 映射到操作系统线程，创建贵（约 1MB 栈）、数量受 OS 限制（几千）。",
                "虚拟线程 = M:N 映射，由 JVM 调度到少量“载体线程(carrier)”上，",
                "          栈存在堆里、按需增长，创建极便宜，可以有几十万个。",
                "",
                "关键点：虚拟线程在阻塞（IO、sleep、锁等待）时会自动让出载体线程，",
                "所以“一个请求一个线程”的阻塞式写法，又能撑起高并发了。");

        Console.table(
                new String[]{"", "平台线程", "虚拟线程"},
                List.of(
                        new String[]{"映射", "1:1 到 OS 线程", "M:N 到载体线程"},
                        new String[]{"栈", "固定大小，约 1MB", "堆上，按需增长"},
                        new String[]{"创建成本", "高（系统调用）", "极低"},
                        new String[]{"数量级", "几千", "几十万到百万"},
                        new String[]{"适合", "CPU 密集", "IO 密集 / 高并发请求"}
                ));
    }

    private static void create() {
        Console.section("13.2 三种创建方式");

        AtomicInteger n = new AtomicInteger();

        Thread t1 = Thread.ofVirtual().name("vt-1").start(n::incrementAndGet);
        Threads.join(t1);
        Console.out("Thread.ofVirtual()", Threads.describe(t1) + " / 虚拟=" + t1.isVirtual());

        Thread t2 = Thread.startVirtualThread(() -> n.incrementAndGet());
        Threads.join(t2);
        Console.out("Thread.startVirtualThread()", "虚拟=" + t2.isVirtual());

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var future = executor.submit(() -> {
                n.incrementAndGet();
                return Thread.currentThread().isVirtual();
            });
            Console.out("newVirtualThreadPerTaskExecutor", "任务跑在虚拟线程上=" + future.get());
        } catch (Exception e) {
            Console.err("提交失败: " + e);
        }

        Console.note(
                "推荐用 Executors.newVirtualThreadPerTaskExecutor()：每个任务一个虚拟线程，",
                "用完 try-with-resources 关闭（会等待所有任务结束）。");
        Console.warn("虚拟线程不要再池化！它就是用来“每个任务新建一个”的，池化反而失去意义。");

        Check.eq("三次创建都执行了", 3, n.get());
        Check.isTrue("t1 是虚拟线程", t1.isVirtual());
    }

    private static void scale() {
        Console.section("13.3 一万个线程，每个睡 100ms");

        int tasks = 10_000;
        AtomicInteger done = new AtomicInteger();
        long start = System.nanoTime();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < tasks; i++) {
                executor.submit(() -> {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    done.incrementAndGet();
                });
            }
        }

        long elapsed = (System.nanoTime() - start) / 1_000_000;
        Console.out("完成任务数", done.get());
        Console.out("总耗时", elapsed + " ms");
        Console.out("平均同时挂起的虚拟线程数",
                String.format("%.0f", done.get() * 100.0 / Math.max(elapsed, 1)));

        Console.note(
                "如果是平台线程，一万个线程光栈就要 10GB，通常直接 OutOfMemoryError: unable to create native thread。",
                "虚拟线程只有几百个载体线程真正占 CPU，其余都在堆里的栈上“睡着”。");

        Check.eq("全部任务完成", tasks, done.get());
        Check.isTrue("耗时远小于串行（10000 × 100ms）", elapsed < 10_000);
    }

    private static void compareWithPlatform() {
        Console.section("13.4 平台线程 vs 虚拟线程：创建 1000 个的成本");

        int count = 1000;

        long platformMs = timeOf(() -> {
            List<Thread> ts = new java.util.ArrayList<>();
            for (int i = 0; i < count; i++) {
                ts.add(Thread.ofPlatform().name("p-" + i).start(() -> Threads.sleep(50)));
            }
            Threads.joinAll(ts, 10_000);
        });

        long virtualMs = timeOf(() -> {
            try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < count; i++) {
                    executor.submit(() -> {
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    });
                }
            }
        });

        Console.out(count + " 个平台线程", platformMs + " ms");
        Console.out(count + " 个虚拟线程", virtualMs + " ms");
        Console.note(
                "两者都要等 50ms，所以差值主要体现在“创建/调度开销”上。",
                "数量越大，差距越明显；到十万级，平台线程往往直接创建失败。");

        Check.isTrue("两种方式都能完成", platformMs > 0 && virtualMs > 0);
    }

    private static void pinning() {
        Console.section("13.5 Pinning：虚拟线程最需要注意的坑");

        Console.note(
                "虚拟线程在阻塞时会把载体线程让出去 —— 但有两种情况会让它“钉住”载体线程：",
                "  1) 在 synchronized 块里阻塞（JDK 21 及以前）；",
                "  2) 调用 native 方法或 JNI。",
                "",
                "一旦钉住，载体线程就被占着，并发能力会退化到平台线程的水平。",
                "JDK 24（JEP 491）已经修复了 synchronized 导致的 pinning，但升级前仍需注意。");

        Console.code("// 反例（JDK 21）：");
        Console.code("synchronized (lock) {");
        Console.code("    socket.read();   // 阻塞时 pin 住载体线程");
        Console.code("}");
        Console.code("// 改法：用 ReentrantLock 代替 synchronized");

        Console.out("排查参数", "-Djdk.tracePinnedThreads=full");
        Console.note(
                "该参数会在虚拟线程被 pin 住时打印完整栈，",
                "线上可以先打开它观察，再决定要不要把 synchronized 换成 ReentrantLock。");

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var ok = executor.submit(() -> {
                Threads.sleep(10);      // 虚拟线程里 sleep 不会 pin
                return Thread.currentThread().isVirtual();
            });
            Console.out("虚拟线程 sleep 后仍是虚拟线程", ok.get());
            Check.isTrue("普通阻塞不 pin", ok.get());
        } catch (Exception e) {
            Console.err("执行失败: " + e);
        }
    }

    private static void cautions() {
        Console.section("13.6 什么时候该用、什么时候别用");

        Console.table(
                new String[]{"场景", "建议"},
                List.of(
                        new String[]{"HTTP 请求处理、DB 查询", "非常适合：一请求一线程，代码还是同步的"},
                        new String[]{"大量并发 IO 的下游调用", "非常适合，配合 Semaphore 做限流"},
                        new String[]{"CPU 密集计算", "别用：虚拟线程不会让 CPU 变多，用 ForkJoin（第 14 章）"},
                        new String[]{"需要线程池限流的场景", "用 Semaphore 限制并发数，而不是限制线程数"},
                        new String[]{"大量 ThreadLocal", "慎用：百万线程 × 每个 TL = 内存爆炸"},
                        new String[]{"synchronized + 阻塞 IO", "注意 pinning（JDK 21），或改用 ReentrantLock"}
                ));

        Console.warn("虚拟线程不是“性能开关”。它解决的是“阻塞式代码的并发密度”，不是“算得更快”。");
    }

    private static void summary() {
        Console.blank();
        Console.point("虚拟线程 = JVM 调度的轻量线程，阻塞时让出载体线程。");
        Console.point("创建用 Thread.ofVirtual() 或 newVirtualThreadPerTaskExecutor()。");
        Console.point("IO 密集型场景收益巨大；CPU 密集型没有收益。");
        Console.point("不要池化虚拟线程；限流用 Semaphore。");
        Console.point("JDK 21 注意 synchronized 里的阻塞会导致 pinning。");
    }

    private static long timeOf(Runnable action) {
        long start = System.nanoTime();
        action.run();
        return (System.nanoTime() - start) / 1_000_000;
    }
}
