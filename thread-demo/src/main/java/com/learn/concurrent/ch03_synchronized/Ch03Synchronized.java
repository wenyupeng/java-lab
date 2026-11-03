package com.learn.concurrent.ch03_synchronized;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * 第 3 章 synchronized：最基础也最容易用错的锁。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道 synchronized 锁的到底是什么（对象头上的 monitor）；</li>
 *   <li>分清实例锁、类锁、同步块；</li>
 *   <li>亲手复现“锁错对象 = 没锁”；</li>
 *   <li>理解可重入，以及锁粒度对吞吐的影响。</li>
 * </ol>
 */
public final class Ch03Synchronized {

    private static final class SafeCounter {
        private int value;

        synchronized void inc() {
            value++;
        }

        synchronized int get() {
            return value;
        }
    }

    /** 两把不同的锁，各锁各的 —— 等于没锁 */
    private static final class TwoLocks {
        private final Object lockA = new Object();
        private final Object lockB = new Object();
        private int value;

        void inc(boolean useA) {
            synchronized (useA ? lockA : lockB) {
                value++;
            }
        }

        int get() {
            return value;
        }
    }

    /** 一把共享的锁 —— 正确 */
    private static final class OneLock {
        private final Object lock = new Object();
        private int value;

        void inc() {
            synchronized (lock) {
                value++;
            }
        }

        int get() {
            return value;
        }
    }

    private static final class Reentrant {
        synchronized void outer(int depth) {
            if (depth == 0) {
                return;
            }
            inner(depth - 1);
        }

        synchronized void inner(int depth) {
            outer(depth);
        }
    }

    private Ch03Synchronized() {
    }

    public static void run() {
        Console.chapter(3, "synchronized —— 锁的到底是什么");

        monitor();
        fixCounter();
        wrongLocks();
        instanceVsClass();
        reentrancy();
        granularity();
        traps();
        summary();
    }

    private static void monitor() {
        Console.section("3.1 锁的本质：对象头上的 monitor");

        Console.note(
                "每个 Java 对象都关联一个 monitor（监视器锁）。",
                "synchronized 做的事情只有三件：进入时加锁、退出时解锁（含异常路径）、",
                "并在加锁/解锁之间建立 happens-before。",
                "",
                "所以关键不是“给方法加个 synchronized”，而是：所有线程是否锁了同一个对象。");

        Console.table(
                new String[]{"写法", "锁的是谁", "作用范围"},
                List.of(
                        new String[]{"synchronized 实例方法", "this", "同一个对象的调用互斥"},
                        new String[]{"synchronized static 方法", "Class 对象", "整个类互斥"},
                        new String[]{"synchronized (obj)", "obj", "所有拿 obj 当锁的代码互斥"},
                        new String[]{"synchronized (this)", "this", "等价于实例方法"}
                ));
    }

    private static void fixCounter() {
        Console.section("3.2 用 synchronized 修好第 2 章的计数器");

        int threads = 8;
        int iterations = 50_000;
        SafeCounter counter = new SafeCounter();

        long start = System.nanoTime();
        List<Thread> ts = Threads.startTogether("ch03-safe-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                counter.inc();
            }
        });
        Threads.joinAll(ts);
        long elapsed = (System.nanoTime() - start) / 1_000_000;

        Console.out("期望 / 实际", (threads * iterations) + " / " + counter.get());
        Console.out("耗时", elapsed + " ms");

        Console.note("加了锁之后一次都不会丢，但代价是：同一时刻只有一个线程能进入临界区。");
        Check.eq("结果精确", (long) threads * iterations, (long) counter.get());
    }

    private static void wrongLocks() {
        Console.section("3.3 反面教材：锁了两个不同的对象");

        int threads = 8;
        int iterations = 50_000;
        long expected = (long) threads * iterations;

        int observed = Integer.MAX_VALUE;
        int rounds = 0;
        while (rounds < 5 && observed >= expected) {
            rounds++;
            TwoLocks two = new TwoLocks();
            List<Thread> ts = Threads.startTogether("ch03-two-", threads,
                    id -> {
                        for (int i = 0; i < iterations; i++) {
                            two.inc(id % 2 == 0);
                        }
                    });
            Threads.joinAll(ts);
            observed = two.get();
        }

        Console.out("期望 / 实测", expected + " / " + observed);
        Console.out("丢失", (expected - observed) + " 次");

        Console.blank();
        OneLock one = new OneLock();
        List<Thread> ts = Threads.startTogether("ch03-one-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                one.inc();
            }
        });
        Threads.joinAll(ts);
        Console.out("改成同一把锁后的实测", one.get());

        Console.warn("两个线程锁了不同对象时，它们根本不互斥 —— 加锁等于没加。");
        Check.isTrue("锁不同对象仍会丢", observed < expected);
        Check.eq("锁同一对象则精确", expected, (long) one.get());
    }

    private static void instanceVsClass() {
        Console.section("3.4 实例锁与类锁是两把不同的锁");

        Dual dual = new Dual();
        CountDownLatch inInstance = new CountDownLatch(1);

        Thread holder = Threads.start("ch03-holder", () -> dual.instancePart(inInstance));
        try {
            inInstance.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long staticWait = timeOf(Dual::staticPart);
        long instanceWait = timeOf(() -> dual.instancePart(null));

        Threads.join(holder);
        Console.note("持锁线程占着实例锁 300ms 时，main 线程调用两个方法：");
        Console.out("  static synchronized", staticWait + " ms");
        Console.out("  main 调用实例 synchronized", instanceWait + " ms");

        Console.note(
                "实例锁锁的是 this，类锁锁的是 Dual.class，两把锁互不相干：",
                "所以静态同步方法可以立刻进入，而实例同步方法要等 300 ms。",
                "常见错误：单例的静态方法和实例方法各自加锁，以为能互斥 —— 实际不能。");

        Check.isTrue("类锁没有被实例锁阻塞", staticWait < 150);
        Check.isTrue("实例锁确实被阻塞了", instanceWait >= 250);
    }

    private static long timeOf(Runnable action) {
        long start = System.nanoTime();
        action.run();
        return (System.nanoTime() - start) / 1_000_000;
    }

    private static final class Dual {
        synchronized void instancePart(CountDownLatch entered) {
            if (entered != null) {
                entered.countDown();
            }
            Threads.sleep(300);
        }

        static synchronized void staticPart() {
            // 只要不是立刻返回，就说明它被别的锁挡住了
            Threads.sleep(5);
        }
    }

    private static void reentrancy() {
        Console.section("3.5 可重入：同一个线程可以重复拿同一把锁");

        Reentrant r = new Reentrant();
        Thread t = Threads.start("ch03-reentrant", () -> r.outer(5));
        Threads.join(t);

        Console.out("递归 5 层的同步方法", t.getState());

        Console.note(
                "如果 synchronized 不可重入，outer() 调用 inner() 时会自己把自己锁死。",
                "JVM 用“持有计数”实现可重入：每进一次 +1，每出一次 -1，归零才真正释放。",
                "ReentrantLock 同样可重入，名字就是这么来的。");

        Check.eq("没有死锁，正常结束", Thread.State.TERMINATED, t.getState());
    }

    private static void granularity() {
        Console.section("3.6 锁粒度：锁得越久，吞吐越低");

        int threads = 8;
        int iterations = 20_000;

        long[] coarse = timeCoarse(threads, iterations);
        long[] fine = timeFine(threads, iterations);

        Console.out("粗粒度（整方法加锁，含额外工作）", coarse[0] + " ms / 结果 " + coarse[1]);
        Console.out("细粒度（只锁自增那一行）", fine[0] + " ms / 结果 " + fine[1]);
        Console.note(
                "临界区里只放“必须互斥的那几行”，其余计算放到锁外面。",
                "但也不要锁得太碎 —— 每次加锁解锁都有成本，而且碎锁容易漏锁。");

        long expected = (long) threads * iterations;
        Check.eq("粗粒度结果正确", expected, coarse[1]);
        Check.eq("细粒度结果正确", expected, fine[1]);
    }

    private static long[] timeCoarse(int threads, int iterations) {
        SafeCounter counter = new SafeCounter();
        long start = System.nanoTime();
        List<Thread> ts = Threads.startTogether("ch03-coarse-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                synchronized (counter) {
                    counter.inc();
                    Math.sqrt(i);      // 模拟“本来不需要互斥”的工作
                }
            }
        });
        Threads.joinAll(ts);
        return new long[]{(System.nanoTime() - start) / 1_000_000, counter.get()};
    }

    private static long[] timeFine(int threads, int iterations) {
        SafeCounter counter = new SafeCounter();
        long start = System.nanoTime();
        List<Thread> ts = Threads.startTogether("ch03-fine-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                counter.inc();         // 只在方法内部锁住自增
            }
        });
        Threads.joinAll(ts);
        return new long[]{(System.nanoTime() - start) / 1_000_000, counter.get()};
    }

    private static void traps() {
        Console.section("3.7 三个必须知道的陷阱");

        Console.point("陷阱 1：锁 String 常量 / 包装类型");
        Console.note(
                "字符串字面量和 Integer 缓存对象是“全局共享”的，",
                "synchronized (\"LOCK\") 会让毫不相关的两段代码互相阻塞，甚至引发死锁。",
                "永远用 private final Object lock = new Object()。");

        Console.blank();
        Console.point("陷阱 2：锁的字段被重新赋值");
        Console.note(
                "private Object lock = new Object(); 之后如果 lock = other，",
                "不同线程可能锁到不同对象。所以锁字段必须 final。");

        Console.blank();
        Console.point("陷阱 3：在锁里调用外部方法（回调、监听器）");
        Console.note(
                "外部代码可能再去拿别的锁，形成锁顺序反转 —— 死锁的经典成因（第 7 章）。",
                "原则：锁里不要调用你无法控制的方法。");

        Console.blank();
        Console.table(
                new String[]{"建议", "原因"},
                List.of(
                        new String[]{"锁对象用 private final", "外部无法干扰，也不会被重赋值"},
                        new String[]{"临界区尽量小", "减少争用，提高吞吐"},
                        new String[]{"不在锁内做 IO / RPC", "慢操作会拖长持锁时间"},
                        new String[]{"不在锁内调用外部回调", "避免锁顺序反转"},
                        new String[]{"优先用现成的并发容器/原子类", "第 8、9 章，通常比自己加锁更快更稳"}
                ));
    }

    private static void summary() {
        Console.blank();
        Console.point("synchronized 锁的是对象，不是代码块。");
        Console.point("实例锁、类锁、任意对象锁是三套独立的锁。");
        Console.point("锁不同对象 = 没锁；锁字段要 final；字符串/包装类不能当锁。");
        Console.point("可重入靠持有计数实现，所以同步方法之间可以互相调用。");
        Console.point("临界区越小越好，但别碎到漏锁。");
    }
}
