package com.learn.concurrent.ch15_performance;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Diagnostics;
import com.learn.concurrent.support.Threads;

import java.lang.management.ThreadInfo;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * 第 15 章 性能与诊断：怎么量、怎么看、怎么定位。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道微基准的四个陷阱，不再相信“随手一测”；</li>
 *   <li>会做带预热的对比测试，能看懂数量级差异；</li>
 *   <li>会用线程转储定位 BLOCKED / WAITING；</li>
 *   <li>知道线上该看哪些指标。</li>
 * </ol>
 */
public final class Ch15Performance {

    private Ch15Performance() {
    }

    public static void run() {
        Console.chapter(15, "性能与诊断 —— 怎么量、怎么看、怎么定位");

        traps();
        benchmark();
        contention();
        threadDump();
        tools();
        summary();
    }

    private static void traps() {
        Console.section("15.1 微基准的四个陷阱");

        Console.table(
                new String[]{"陷阱", "后果", "对策"},
                List.of(
                        new String[]{"没有预热", "测的是解释执行/JIT 编译时间", "先跑几千次，再测"},
                        new String[]{"死代码消除", "结果没被用到，整段被优化掉", "把结果打印或累加后输出"},
                        new String[]{"测量本身的开销", "nanoTime 调用比操作还贵", "内层循环批量执行"},
                        new String[]{"环境噪声", "GC、其他进程、CPU 降频", "多轮取中位数，看数量级而非小数点"}
                ));

        Console.warn("真实的 JVM 基准请用 JMH（OpenJDK 官方），不要手写。");
        Console.note("本节的对比只为展示数量级差异，不作为生产结论。");
    }

    private static void benchmark() {
        Console.section("15.2 带预热的对比：synchronized vs AtomicLong vs LongAdder");

        int threads = 8;
        int iterations = 300_000;
        long expected = (long) threads * iterations;

        // 预热：让 JIT 把三条路径都编译了
        runSync(threads, 20_000);
        runAtomic(threads, 20_000);
        runAdder(threads, 20_000);

        long syncMs = timeOf(() -> runSync(threads, iterations));
        long atomicMs = timeOf(() -> runAtomic(threads, iterations));
        long adderMs = timeOf(() -> runAdder(threads, iterations));

        long totalOps = expected;
        Console.table(
                new String[]{"实现", "耗时(ms)", "吞吐(万次/秒)", "结果"},
                List.of(
                        new String[]{"synchronized", String.valueOf(syncMs), rate(totalOps, syncMs), String.valueOf(expected)},
                        new String[]{"AtomicLong", String.valueOf(atomicMs), rate(totalOps, atomicMs), String.valueOf(expected)},
                        new String[]{"LongAdder", String.valueOf(adderMs), rate(totalOps, adderMs), String.valueOf(expected)}
                ));

        Console.note(
                "竞争激烈时，LongAdder 通常明显快于 AtomicLong（分散热点），",
                "而 synchronized 的差距取决于临界区大小和 JVM 的锁优化。",
                "但如果竞争很低，三者差别可能很小 —— 不要盲目换实现。");

        Check.eq("synchronized 结果正确", expected, runSync(threads, iterations));
        Check.eq("AtomicLong 结果正确", expected, runAtomic(threads, iterations));
        Check.eq("LongAdder 结果正确", expected, runAdder(threads, iterations));
    }

    private static String rate(long ops, long millis) {
        if (millis <= 0) {
            return ">9999";
        }
        return String.format("%.1f", ops / (double) millis * 1000 / 10_000);
    }

    private static long runSync(int threads, int iterations) {
        Object lock = new Object();
        int[] value = {0};
        List<Thread> ts = Threads.startTogether("ch15-sync-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                synchronized (lock) {
                    value[0]++;
                }
            }
        });
        Threads.joinAll(ts);
        return value[0];
    }

    private static long runAtomic(int threads, int iterations) {
        AtomicLong value = new AtomicLong();
        List<Thread> ts = Threads.startTogether("ch15-atomic-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                value.incrementAndGet();
            }
        });
        Threads.joinAll(ts);
        return value.get();
    }

    private static long runAdder(int threads, int iterations) {
        LongAdder value = new LongAdder();
        List<Thread> ts = Threads.startTogether("ch15-adder-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                value.increment();
            }
        });
        Threads.joinAll(ts);
        return value.sum();
    }

    private static void contention() {
        Console.section("15.3 观测锁竞争：BLOCKED 线程数");

        Object hotLock = new Object();
        AtomicInteger maxBlocked = new AtomicInteger();
        CountDownLatch release = new CountDownLatch(1);

        List<Thread> workers = Threads.startTogether("ch15-contend-", 6, id -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            for (int i = 0; i < 200; i++) {
                synchronized (hotLock) {
                    Threads.sleep(1);
                }
            }
        });

        release.countDown();
        long deadline = System.nanoTime() + 1_500_000_000L;
        while (System.nanoTime() < deadline) {
            int blocked = 0;
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                if (t.getName().startsWith("ch15-contend-") && t.getState() == Thread.State.BLOCKED) {
                    blocked++;
                }
            }
            maxBlocked.accumulateAndGet(blocked, Math::max);
            Threads.sleep(5);
        }
        Threads.joinAll(workers, 10_000);

        Console.out("观测到的最大 BLOCKED 线程数", maxBlocked.get());
        Console.out("JVM 线程总数", Diagnostics.mx().getThreadCount());
        Console.out("JVM 峰值线程数", Diagnostics.mx().getPeakThreadCount());

        Console.note(
                "BLOCKED 只统计“等 monitor 锁”；等 ReentrantLock / 队列 / IO 的线程是 WAITING。",
                "线上如果 BLOCKED 线程数持续上升，基本可以断定有热点锁。");

        Check.isTrue("确实出现了锁竞争", maxBlocked.get() >= 1);
    }

    private static void threadDump() {
        Console.section("15.4 线程转储：现场唯一可信的证据");

        List<Thread> all = List.copyOf(Thread.getAllStackTraces().keySet());
        Console.out("线程总数", all.size());

        all.stream()
                .sorted(Comparator.comparing(Thread::getName))
                .limit(12)
                .forEach(t -> Console.raw(String.format("%-28s %-14s %s",
                        t.getName(), t.getState(), t.isDaemon() ? "daemon" : "")));

        Thread blocked = all.stream()
                .filter(t -> t.getName().startsWith("ch07-deadlock"))
                .findFirst()
                .orElse(null);

        if (blocked != null) {
            Console.blank();
            Console.point("第 7 章故意留下的死锁线程，现在还在：");
            Diagnostics.printStack(blocked, 4);
        }

        Console.blank();
        Console.note(
                "看线程转储的顺序：",
                "  1) 先看有没有 \"Found one Java-level deadlock\"；",
                "  2) 再看 BLOCKED 的线程，它们的 lock owner 是谁；",
                "  3) 最后看大量 WAITING 的线程卡在哪个方法（连接池？队列？）。");

        Check.isTrue("至少能看到自己的线程", all.size() > 5);
    }

    private static void tools() {
        Console.section("15.5 工具清单");

        Console.table(
                new String[]{"工具", "用途", "常用命令"},
                List.of(
                        new String[]{"jps", "找 Java 进程 pid", "jps -l"},
                        new String[]{"jstack", "线程转储", "jstack <pid> > dump.txt"},
                        new String[]{"jcmd", "瑞士军刀", "jcmd <pid> Thread.print"},
                        new String[]{"jstat", "GC / 内存", "jstat -gcutil <pid> 1000"},
                        new String[]{"jconsole / JMC", "可视化监控、检测死锁", "GUI"},
                        new String[]{"async-profiler", "CPU / 锁火焰图", "profiler.sh -e lock -d 30 <pid>"},
                        new String[]{"JMH", "可信的微基准", "mvn 依赖后写 @Benchmark"}
                ));

        Console.out("本进程 pid", ProcessHandle.current().pid());
        Console.out("可用处理器", Runtime.getRuntime().availableProcessors());
        Console.out("堆使用", usedHeap());
    }

    private static String usedHeap() {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        return used / 1024 / 1024 + " MB / " + rt.maxMemory() / 1024 / 1024 + " MB";
    }

    private static void summary() {
        Console.blank();
        Console.point("手写基准不可信，能上 JMH 就上 JMH；至少要有预热和结果校验。");
        Console.point("锁竞争看 BLOCKED；资源等待看 WAITING。");
        Console.point("线程转储是排查并发问题的第一现场，平时就要保证线程有名字。");
        Console.point("先量再优化：没有数据支撑的“优化”通常是负优化。");
    }

    private static long timeOf(Runnable action) {
        long start = System.nanoTime();
        action.run();
        return (System.nanoTime() - start) / 1_000_000;
    }
}
