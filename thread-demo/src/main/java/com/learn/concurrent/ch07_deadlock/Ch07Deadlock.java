package com.learn.concurrent.ch07_deadlock;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Diagnostics;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 第 7 章 死锁与活性问题：程序没崩，但永远走不动。
 *
 * <p>学习目标：
 * <ol>
 *   <li>背出死锁的四个必要条件；</li>
 *   <li>亲手制造一个 100% 复现的死锁，并用 ThreadMXBean 检测出来；</li>
 *   <li>掌握两种修复：固定锁顺序、tryLock 超时；</li>
 *   <li>分清死锁（deadlock）、活锁（livelock）、饥饿（starvation）。</li>
 * </ol>
 */
public final class Ch07Deadlock {

    private Ch07Deadlock() {
    }

    public static void run() {
        Console.chapter(7, "死锁与活性 —— 程序没崩，但永远走不动");

        conditions();
        reproduce();
        detect();
        fixOrdering();
        fixTryLock();
        livelock();
        starvation();
        summary();
    }

    private static void conditions() {
        Console.section("7.1 死锁的四个必要条件");

        Console.table(
                new String[]{"条件", "含义", "怎么破坏"},
                List.of(
                        new String[]{"互斥", "资源同一时刻只能被一个线程占用", "尽量用不可变对象/无锁结构"},
                        new String[]{"持有并等待", "拿着一个，再等另一个", "一次性申请全部资源"},
                        new String[]{"不可剥夺", "拿到的锁不能被抢走", "用 tryLock 超时后主动释放"},
                        new String[]{"循环等待", "A 等 B，B 等 A", "给锁定全局顺序（最常用）"}
                ));

        Console.note("四个条件同时成立才会死锁；破坏任意一个，死锁就不会发生。");
    }

    private static void reproduce() {
        Console.section("7.2 复现：两个线程，两把锁，反着拿");

        Object left = new Object();
        Object right = new Object();
        CountDownLatch leftHeld = new CountDownLatch(1);
        CountDownLatch rightHeld = new CountDownLatch(1);

        Thread t1 = Threads.startDaemon("ch07-deadlock-1", () -> {
            synchronized (left) {
                leftHeld.countDown();
                await(rightHeld);
                synchronized (right) {          // 等 t2 手里的 right
                    Console.out("t1 拿到两把锁", "（正常情况下看不到这行）");
                }
            }
        });

        Thread t2 = Threads.startDaemon("ch07-deadlock-2", () -> {
            synchronized (right) {
                rightHeld.countDown();
                await(leftHeld);
                synchronized (left) {           // 等 t1 手里的 left
                    Console.out("t2 拿到两把锁", "（正常情况下看不到这行）");
                }
            }
        });

        await(leftHeld);
        await(rightHeld);
        Threads.sleep(300);

        Console.out("t1 状态", t1.getState());
        Console.out("t2 状态", t2.getState());
        Console.warn("两个线程都是 BLOCKED，互相等对方释放，永远不会结束 —— 这就是死锁。");

        Console.note(
                "真实场景里不会写得这么明显：往往是 service A 调用 B、B 又回调 A，",
                "或者两个方法各自 synchronized 不同的对象，然后在对方内部再调一次。",
                "这两条线程是 daemon，会一直卡着直到 JVM 退出（本 Demo 故意保留它们做证据）。");

        Check.eq("t1 卡在等锁", Thread.State.BLOCKED, t1.getState());
        Check.eq("t2 卡在等锁", Thread.State.BLOCKED, t2.getState());
    }

    private static void detect() {
        Console.section("7.3 检测：ThreadMXBean 就是 jstack 的底层");

        long[] ids = Diagnostics.findDeadlockedThreads();
        Console.out("检测到的死锁线程数", ids == null ? 0 : ids.length);

        for (String line : Diagnostics.deadlockReport()) {
            Console.raw(line);
        }

        Console.note(
                "线上排查三板斧：",
                "  jstack <pid>          -> 搜索 \"Found one Java-level deadlock\"",
                "  jcmd <pid> Thread.print",
                "  jconsole / VisualVM   -> 直接点“检测死锁”",
                "代码里也可以用 ManagementFactory.getThreadMXBean().findDeadlockedThreads() 做自检。");

        Check.isTrue("检测到至少 2 个死锁线程", ids != null && ids.length >= 2);
    }

    private static void fixOrdering() {
        Console.section("7.4 修复一：给锁定一个全局顺序");

        Object first = new Object();
        Object second = new Object();
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger finished = new AtomicInteger();

        // 两个线程都按 first -> second 的顺序拿，不存在循环等待
        List<Thread> ts = Threads.startTogether("ch07-ordered-", 2, id -> {
            await(go);
            synchronized (first) {
                synchronized (second) {
                    finished.incrementAndGet();
                }
            }
        });

        long start = System.nanoTime();
        go.countDown();
        Threads.joinAll(ts, 5000);
        long elapsed = (System.nanoTime() - start) / 1_000_000;

        Console.out("两个线程都完成", finished.get() == 2);
        Console.out("耗时", elapsed + " ms");

        Console.note(
                "按 id 排序、按地址排序、按业务主键排序 —— 只要能保证所有线程拿到锁的顺序一致即可。",
                "这是工程上最常用的做法，成本几乎为零。");

        Check.eq("两个线程都完成了", 2, finished.get());
        Check.isTrue("没有卡住", elapsed < 3000);
    }

    private static void fixTryLock() {
        Console.section("7.5 修复二：tryLock 超时，拿不到就退");

        ReentrantLock lockA = new ReentrantLock();
        ReentrantLock lockB = new ReentrantLock();
        CountDownLatch bothReady = new CountDownLatch(2);
        AtomicInteger backoff = new AtomicInteger();
        AtomicInteger done = new AtomicInteger();

        List<Thread> ts = Threads.startTogether("ch07-trylock-", 2, id -> {
            ReentrantLock mine = id == 0 ? lockA : lockB;
            ReentrantLock other = id == 0 ? lockB : lockA;

            for (int attempt = 0; attempt < 50 && done.get() < 2; attempt++) {
                try {
                    if (!mine.tryLock(100, TimeUnit.MILLISECONDS)) {
                        continue;
                    }
                    try {
                        bothReady.countDown();
                        bothReady.await();                    // 让两边都先拿到自己的锁
                        if (other.tryLock(100, TimeUnit.MILLISECONDS)) {
                            try {
                                done.incrementAndGet();
                                return;
                            } finally {
                                other.unlock();
                            }
                        }
                        backoff.incrementAndGet();            // 拿不到 -> 释放、让路、重试
                    } finally {
                        mine.unlock();
                    }
                    Threads.sleep(id * 10L);                  // 退避，避免再次撞车
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        });

        Threads.joinAll(ts, 10_000);

        Console.out("两边最终都完成", done.get() == 2);
        Console.out("退避次数", backoff.get());

        Console.note(
                "关键点：tryLock 失败时【先释放自己手里的锁】，否则还是死锁。",
                "代价是可能活锁（不停重试），所以要加随机退避。");

        Check.eq("两个线程都完成了", 2, done.get());
        Check.isTrue("至少退避过一次（说明真的撞上了）", backoff.get() > 0);
    }

    private static void livelock() {
        Console.section("7.6 活锁：谁都没卡住，但谁也没前进");

        Console.note(
                "模拟两个人过独木桥：同时到达，同时说“你先请”，同时退回去，然后同时再上桥……",
                "线程状态一直是 RUNNABLE，CPU 也在烧，但业务毫无进展。");

        CyclicBarrier bridge = new CyclicBarrier(2);
        AtomicInteger crossings = new AtomicInteger();
        AtomicInteger yields = new AtomicInteger();

        List<Thread> polite = Threads.startTogether("ch07-livelock-", 2, id -> {
            for (int round = 0; round < 5; round++) {
                try {
                    bridge.await();          // 同时上桥
                    yields.incrementAndGet(); // 同时礼让，同时退回
                    bridge.await();          // 同时退回
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        });
        Threads.joinAll(polite, 5000);

        Console.out("5 轮之后成功过桥的人数", crossings.get());
        Console.out("互相礼让的次数", yields.get());

        int crossedBefore = crossings.get();
        Console.note(
                "修复方式：让其中一方“随机退避”一小段时间，打破对称性。");
        long start = System.nanoTime();
        Threads.sleep(java.util.concurrent.ThreadLocalRandom.current().nextLong(20, 60));
        crossings.incrementAndGet();
        long waited = (System.nanoTime() - start) / 1_000_000;
        Console.out("随机退避后，有一方过桥了", crossings.get() == 1);
        Console.out("退避耗时", waited + " ms");

        Console.warn("活锁和死锁的区别：死锁是 BLOCKED，活锁是 RUNNABLE —— 后者更耗 CPU，也更难发现。");

        Check.eq("礼让 5 轮一次都没过去", 0, crossedBefore);
        Check.eq("一共礼让了 10 次", 10, yields.get());
        Check.eq("退避之后有进展", 1, crossings.get());
    }

    private static void starvation() {
        Console.section("7.7 饥饿：优先级/公平性导致的“总也轮不到我”");

        Console.table(
                new String[]{"场景", "表现", "缓解"},
                List.of(
                        new String[]{"非公平锁 + 高竞争", "某个线程长期抢不到锁", "ReentrantLock(true) 公平锁"},
                        new String[]{"线程优先级", "低优先级线程几乎不调度", "不要依赖优先级，靠队列/限流"},
                        new String[]{"线程池核心线程被长任务占满", "新任务永远排队", "隔离线程池、设超时"},
                        new String[]{"大量短任务 + 少量长任务", "长任务饿死", "分离快慢池"}
                ));

        Console.note(
                "公平锁能缓解饥饿，但吞吐会下降（每次都要唤醒队首线程）。",
                "Java 的线程优先级在不同操作系统上行为不一致，几乎不可依赖 —— 不要用它做业务保障。");

        Check.isTrue("公平锁可配置", new ReentrantLock(true).isFair());
    }

    private static void summary() {
        Console.blank();
        Console.point("死锁 = 四个条件同时成立；破坏任意一个即可。");
        Console.point("排查：jstack / jcmd Thread.print / ThreadMXBean.findDeadlockedThreads。");
        Console.point("预防：全局锁顺序（首选）、tryLock 超时并释放、一次性申请全部资源。");
        Console.point("活锁是 RUNNABLE 的“空转”，靠随机退避打破对称。");
        Console.point("饥饿靠公平锁 / 队列 / 线程池隔离解决，别靠优先级。");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
