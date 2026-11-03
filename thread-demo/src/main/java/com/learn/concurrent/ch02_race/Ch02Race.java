package com.learn.concurrent.ch02_race;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 第 2 章 竞态条件：并发 bug 的源头。
 *
 * <p>学习目标：
 * <ol>
 *   <li>看清 {@code i++} 不是一步，而是“读-改-写”三步；</li>
 *   <li>亲手制造“丢失更新”，并理解它为什么几乎必然发生；</li>
 *   <li>认识 check-then-act 这类复合操作；</li>
 *   <li>明白 volatile 解决不了 {@code i++} —— 它不保证原子性。</li>
 * </ol>
 */
public final class Ch02Race {

    /** 故意不加任何同步的计数器 */
    private static final class UnsafeCounter {
        private int value;

        void inc() {
            value++; // 读 value -> +1 -> 写回，三步之间随时可能被切走
        }

        int get() {
            return value;
        }
    }

    /** 加了 volatile 的计数器：可见性有了，原子性仍然没有 */
    private static final class VolatileCounter {
        private volatile int value;

        void inc() {
            value++;
        }

        int get() {
            return value;
        }
    }

    /** 正确的计数器 */
    private static final class SafeCounter {
        private int value;

        synchronized void inc() {
            value++;
        }

        int get() {
            return value;
        }
    }

    private Ch02Race() {
    }

    public static void run() {
        Console.chapter(2, "竞态条件 —— i++ 为什么不是原子的");

        threeSteps();
        lostUpdate();
        volatileIsNotEnough();
        checkThenAct();
        compoundOperation();
        summary();
    }

    private static void threeSteps() {
        Console.section("2.1 i++ 的三步：读、改、写");

        Console.note(
                "value++ 在字节码层面大致是：",
                "  1) getfield  把 value 从堆读进寄存器",
                "  2) iadd      加 1",
                "  3) putfield  写回堆",
                "",
                "两个线程同时执行时，可能都读到 5，都算出 6，都写回 6 —— 两次自增只生效了一次。",
                "这叫 lost update（丢失更新）。");

        int v = 5;
        int a = v;   // 线程 A 读
        int b = v;   // 线程 B 读（还没人写回）
        a = a + 1;   // A 改
        b = b + 1;   // B 改
        v = a;       // A 写
        v = b;       // B 写，覆盖了 A
        Console.out("两次自增后的结果", v + "（期望 7，实际 6）");

        Check.eq("丢失更新的最小复现", 6, v);
    }

    private static void lostUpdate() {
        Console.section("2.2 实测：8 个线程各加 5 万次");

        int threads = 8;
        int iterations = 50_000;
        long expected = (long) threads * iterations;

        int observed = Integer.MAX_VALUE;
        int rounds = 0;
        while (rounds < 5 && observed >= expected) {
            rounds++;
            observed = runUnsafe(threads, iterations);
        }

        Console.out("期望值", expected);
        Console.out("实测值", observed);
        Console.out("丢失", (expected - observed) + " 次");
        Console.out("尝试轮次", rounds);

        Console.note(
                "几乎每一轮都会丢。因为 8 个线程在同一个 value 上做“读-改-写”，",
                "时间窗口重叠是常态，不重叠才是偶然。");

        Check.isTrue("确实出现了丢失更新", observed < expected);
        Check.isTrue("丢失量通常不是个位数", expected - observed > 100);
    }

    private static int runUnsafe(int threads, int iterations) {
        UnsafeCounter counter = new UnsafeCounter();
        List<Thread> list = Threads.startTogether("ch02-unsafe-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                counter.inc();
            }
        });
        Threads.joinAll(list);
        return counter.get(); // join 建立了 happens-before，这里能看到最终值
    }

    private static void volatileIsNotEnough() {
        Console.section("2.3 volatile 能解决可见性，但解决不了原子性");

        int threads = 8;
        int iterations = 50_000;
        long expected = (long) threads * iterations;

        int observed = Integer.MAX_VALUE;
        int rounds = 0;
        while (rounds < 5 && observed >= expected) {
            rounds++;
            VolatileCounter counter = new VolatileCounter();
            List<Thread> ts = Threads.startTogether("ch02-volatile-", threads, id -> {
                for (int i = 0; i < iterations; i++) {
                    counter.inc();
                }
            });
            Threads.joinAll(ts);
            observed = counter.get();
        }

        Console.out("volatile 计数器的期望值", expected);
        Console.out("实测值", observed);
        Console.out("丢失", (expected - observed) + " 次");

        Console.note(
                "volatile 保证的是“每次读都去主内存读、每次写都刷回主内存”，",
                "但 value++ 依然是三步，两个线程仍可能读到同一个旧值。",
                "volatile 适合做“状态标志”，不适合做“计数器”。");

        Check.isTrue("volatile 版仍然会丢", observed < expected);

        Console.blank();
        Console.point("对照实验：synchronized 版一次都不丢");
        SafeCounter safe = new SafeCounter();
        List<Thread> ts = Threads.startTogether("ch02-safe-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                safe.inc();
            }
        });
        Threads.joinAll(ts);
        Console.out("synchronized 实测值", safe.get());
        Check.eq("synchronized 结果精确", expected, (long) safe.get());
    }

    private static void checkThenAct() {
        Console.section("2.4 check-then-act：先检查再操作，中间被别人插队");

        Map<String, String> map = new java.util.concurrent.ConcurrentHashMap<>();
        AtomicInteger inserted = new AtomicInteger();
        CountDownLatch bothChecked = new CountDownLatch(2);

        Runnable putIfAbsent = () -> {
            if (map.get("key") == null) {          // 检查
                bothChecked.countDown();
                try {
                    bothChecked.await();           // 让两个线程都完成“检查”再动手
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                map.put("key", Thread.currentThread().getName());  // 操作
                inserted.incrementAndGet();
            }
        };

        Threads.joinAll(Threads.startTogether("ch02-cta-", 2, id -> putIfAbsent.run()));

        Console.out("map 最终大小", map.size());
        Console.out("“插入成功”的线程数", inserted.get());
        Console.out("最终值", map.get("key"));

        Console.note(
                "两个线程都看到 key 不存在，于是都执行了 put —— 后写的覆盖先写的。",
                "注意这里用的是线程安全的 ConcurrentHashMap，map 本身没坏（还是 1 个键），",
                "但“检查 + 写入”这两步合起来不原子，业务上“插入”被记了两次。",
                "正确做法：ConcurrentHashMap.putIfAbsent / computeIfAbsent（第 9 章）。",
                "如果换成普通 HashMap，并发 put 还可能导致结构损坏（size 变成 2、甚至死循环）。");

        Check.eq("两个线程都以为插入成功", 2, inserted.get());
        Check.eq("实际只有一个键", 1, map.size());
    }

    private static void compoundOperation() {
        Console.section("2.5 另一种竞态：边遍历边修改");

        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        RuntimeException caught = null;
        try {
            for (String s : list) {
                if ("a".equals(s)) {
                    list.remove("c");  // 删除“不是当前元素”的另一个元素，迭代器立刻发现
                }
            }
        } catch (RuntimeException e) {
            caught = e;
        }

        Console.out("异常", caught);
        Console.note(
                "ArrayList 的迭代器记录着 modCount，发现“遍历期间被改了”就抛 ConcurrentModificationException。",
                "这叫 fail-fast：宁可立刻失败，也不返回一个自相矛盾的结果。",
                "注意：它只是“尽力检测”，并不保证一定能抓到 —— 不能拿它当同步手段。");

        Check.isTrue("触发了 ConcurrentModificationException",
                caught instanceof ConcurrentModificationException);

        Console.blank();
        Console.table(
                new String[]{"写法", "是否原子", "说明"},
                List.of(
                        new String[]{"i++", "否", "读-改-写三步"},
                        new String[]{"if (x == null) x = ...", "否", "check-then-act"},
                        new String[]{"迭代时 remove", "否", "结构被修改"},
                        new String[]{"a += b", "否", "同上，读-改-写"},
                        new String[]{"list.add(x)", "否", "内部 size+1 与数组赋值之间可能插队"}
                ));
    }

    private static void summary() {
        Console.blank();
        Console.point("竞态三要素：共享状态 + 可变 + 非原子操作。去掉任意一个，竞态就消失。");
        Console.point("i++、+=、check-then-act 都不是原子操作。");
        Console.point("volatile 只治可见性，不治原子性。");
        Console.point("修法只有三种：不共享、不可变、加同步（或用并发容器/原子类）。");
    }
}
