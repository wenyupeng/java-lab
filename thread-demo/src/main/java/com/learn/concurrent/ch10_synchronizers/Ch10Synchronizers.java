package com.learn.concurrent.ch10_synchronizers;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Exchanger;
import java.util.concurrent.Phaser;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 第 10 章 同步器：CountDownLatch / CyclicBarrier / Semaphore / Phaser / Exchanger。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道每个同步器解决的是哪种“线程之间的协调”问题；</li>
 *   <li>会用 CountDownLatch 做发令枪和等待完成；</li>
 *   <li>会用 Semaphore 做限流，并验证“同时最多 N 个”；</li>
 *   <li>遇到多阶段并行任务时，想到 Phaser。</li>
 * </ol>
 */
public final class Ch10Synchronizers {

    private Ch10Synchronizers() {
    }

    public static void run() {
        Console.chapter(10, "同步器 —— 让线程互相等待、互相通知");

        latch();
        barrier();
        semaphore();
        phaser();
        exchanger();
        compare();
    }

    private static void latch() {
        Console.section("10.1 CountDownLatch：一次性的倒计时门闩");

        CountDownLatch startGun = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(3);
        long[] startTimes = new long[3];

        List<Thread> workers = Threads.startTogether("ch10-latch-", 3, id -> {
            try {
                startGun.await();              // 等发令枪
                startTimes[id] = System.nanoTime();
                Threads.sleep(100 + id * 50L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                finished.countDown();          // 完成后减一
            }
        });

        Threads.sleep(100);
        Console.out("发令前三人的状态", Threads.describe(workers.get(0)));
        long t0 = System.nanoTime();
        startGun.countDown();                  // 发令
        await(finished);
        long elapsed = (System.nanoTime() - t0) / 1_000_000;

        Console.out("三人几乎同时起跑（首尾相差 ms）",
                (Math.max(Math.max(startTimes[0], startTimes[1]), startTimes[2])
                        - Math.min(Math.min(startTimes[0], startTimes[1]), startTimes[2])) / 1_000_000);
        Console.out("全部完成耗时", elapsed + " ms");

        Console.note(
                "CountDownLatch 是一次性的：计数归零后不能重置，再 await 会立刻返回。",
                "典型用法：发令枪（1 个）、等待 N 个任务完成（N 个）、服务启动检查（多个组件就绪）。");

        Check.isTrue("最慢的线程约 200ms，因此总耗时不少于 150ms", elapsed >= 150);
        Check.eq("倒计时归零", 0L, finished.getCount());
    }

    private static void barrier() {
        Console.section("10.2 CyclicBarrier：可重用的栅栏");

        int parties = 3;
        AtomicInteger round = new AtomicInteger();
        CyclicBarrier barrier = new CyclicBarrier(parties, () -> {
            int r = round.incrementAndGet();
            Console.out("  第 " + r + " 轮：三方都到齐了", Thread.currentThread().getName());
        });

        List<Thread> ts = Threads.startTogether("ch10-barrier-", parties, id -> {
            for (int i = 0; i < 2; i++) {
                Threads.sleep(50 + id * 20L);      // 各自干活，耗时不同
                try {
                    barrier.await(2, TimeUnit.SECONDS);   // 等其他人
                } catch (Exception e) {
                    Console.err("栅栏异常: " + e);
                    return;
                }
            }
        });
        Threads.joinAll(ts, 5000);

        Console.out("完成的轮数", round.get());
        Console.note(
                "CyclicBarrier 可以重复使用（自动重置），适合“分阶段、每阶段都要对齐”的并行计算。",
                "如果某个线程超时或中断，栅栏会 broken，其他线程收到 BrokenBarrierException。");

        Check.eq("两轮都对齐了", 2, round.get());
    }

    private static void semaphore() {
        Console.section("10.3 Semaphore：同时最多 N 个");

        int permits = 3;
        Semaphore semaphore = new Semaphore(permits);
        AtomicInteger current = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();

        List<Thread> ts = Threads.startTogether("ch10-sem-", 10, id -> {
            try {
                semaphore.acquire();
                try {
                    int now = current.incrementAndGet();
                    peak.accumulateAndGet(now, Math::max);
                    Threads.sleep(50);
                } finally {
                    current.decrementAndGet();
                    semaphore.release();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        Threads.joinAll(ts, 5000);

        Console.out("许可数", permits);
        Console.out("观察到的最大并发", peak.get());
        Console.out("剩余许可", semaphore.availablePermits());

        Console.note(
                "Semaphore 不绑定线程：谁 acquire 都行，谁 release 都行（也可以跨线程释放）。",
                "典型用途：限流（数据库连接、外部 API 调用）、资源池。",
                "注意：release() 次数多于 acquire() 会让许可无限增长，务必写在 finally 里。");

        Check.eq("最大并发正好是 3", 3, peak.get());
        Check.eq("许可全部归还", permits, semaphore.availablePermits());
    }

    private static void phaser() {
        Console.section("10.4 Phaser：多阶段、可动态增减的栅栏");

        AtomicInteger phases = new AtomicInteger();
        Phaser phaser = new Phaser(3) {
            @Override
            protected boolean onAdvance(int phase, int registeredParties) {
                phases.incrementAndGet();
                Console.out("  阶段 " + phase + " 完成", "剩余参与方 " + registeredParties);
                return phase >= 2;         // 3 个阶段后终止
            }
        };

        List<Thread> ts = Threads.startTogether("ch10-phaser-", 3, id -> {
            for (int i = 0; i < 3; i++) {
                Threads.sleep(30 + id * 10L);
                phaser.arriveAndAwaitAdvance();   // 到齐才进入下一阶段
            }
            phaser.arriveAndDeregister();          // 退出并注销
        });
        Threads.joinAll(ts, 5000);

        Console.out("总阶段数", phases.get());
        Console.out("phaser 是否已终止", phaser.isTerminated());

        Console.note(
                "Phaser 可以理解为“可重用 + 可动态注册 + 多阶段”的 CyclicBarrier，",
                "适合 ForkJoin 之外的自定义多阶段流水线。日常业务用 CyclicBarrier 就够了。");

        Check.eq("三个阶段", 3, phases.get());
        Check.isTrue("已终止", phaser.isTerminated());
    }

    private static void exchanger() {
        Console.section("10.5 Exchanger：两个线程交换数据");

        Exchanger<String> exchanger = new Exchanger<>();
        String[] received = new String[2];

        List<Thread> ts = Threads.startTogether("ch10-exchanger-", 2, id -> {
            String mine = id == 0 ? "缓冲区A" : "缓冲区B";
            try {
                received[id] = exchanger.exchange(mine, 2, TimeUnit.SECONDS);
            } catch (Exception e) {
                Console.err("交换失败: " + e);
            }
        });
        Threads.joinAll(ts, 5000);

        Console.out("线程 0 收到", received[0]);
        Console.out("线程 1 收到", received[1]);

        Console.note(
                "典型场景：两个线程用两个缓冲区轮流处理，交换一下就能复用内存（双缓冲）。",
                "它只在“两个线程”之间配对，多个线程会随机两两配对。");

        Check.eq("线程 0 拿到 B", "缓冲区B", received[0]);
        Check.eq("线程 1 拿到 A", "缓冲区A", received[1]);
    }

    private static void compare() {
        Console.section("10.6 同步器选型");

        Console.table(
                new String[]{"同步器", "解决什么", "是否可重用"},
                List.of(
                        new String[]{"CountDownLatch", "等 N 件事完成 / 发令枪", "否，一次性"},
                        new String[]{"CyclicBarrier", "N 个线程互相等齐", "是"},
                        new String[]{"Semaphore", "限制同时进行的数量", "是"},
                        new String[]{"Phaser", "多阶段 + 动态增减参与方", "是"},
                        new String[]{"Exchanger", "两个线程交换数据", "是"},
                        new String[]{"CompletableFuture", "异步编排（第 12 章）", "是"}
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
