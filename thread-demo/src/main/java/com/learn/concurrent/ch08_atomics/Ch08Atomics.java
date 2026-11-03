package com.learn.concurrent.ch08_atomics;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicStampedReference;
import java.util.concurrent.atomic.LongAdder;

/**
 * 第 8 章 原子类与 CAS：不用锁也能保证原子性。
 *
 * <p>学习目标：
 * <ol>
 *   <li>理解 CAS（比较并交换）是硬件指令，不是“加锁的语法糖”；</li>
 *   <li>会用 AtomicInteger / AtomicReference 写无锁累加；</li>
 *   <li>知道 ABA 问题，并会用 AtomicStampedReference 解决；</li>
 *   <li>知道高并发计数为什么要用 LongAdder。</li>
 * </ol>
 */
public final class Ch08Atomics {

    private Ch08Atomics() {
    }

    public static void run() {
        Console.chapter(8, "原子类与 CAS —— 无锁的代价与收益");

        casConcept();
        atomicInteger();
        casLoop();
        aba();
        longAdder();
        summary();
    }

    private static void casConcept() {
        Console.section("8.1 CAS：一条 CPU 指令");

        Console.note(
                "CAS(expect, update) 的语义：如果当前值等于 expect，就改成 update；否则什么都不做。",
                "整个过程由 CPU 保证原子性（x86 的 lock cmpxchg），不需要操作系统加锁。",
                "",
                "所以原子类的套路是：读当前值 -> 算新值 -> CAS 回去，失败就重来（自旋）。");

        Console.table(
                new String[]{"", "synchronized", "CAS"},
                List.of(
                        new String[]{"实现层", "JVM monitor", "CPU 原子指令"},
                        new String[]{"阻塞", "抢不到就挂起", "自旋重试，不挂起"},
                        new String[]{"适合", "临界区里有复杂逻辑", "单个变量的简单更新"},
                        new String[]{"风险", "死锁、上下文切换", "ABA、高竞争时空转烧 CPU"}
                ));
    }

    private static void atomicInteger() {
        Console.section("8.2 AtomicInteger：把 i++ 变成原子操作");

        AtomicInteger counter = new AtomicInteger();
        int threads = 8;
        int iterations = 50_000;

        List<Thread> ts = Threads.startTogether("ch08-atomic-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                counter.incrementAndGet();
            }
        });
        Threads.joinAll(ts);

        Console.out("期望 / 实际", (long) threads * iterations + " / " + counter.get());

        // 常用方法一览
        AtomicInteger demo = new AtomicInteger(10);
        Console.out("getAndIncrement()", demo.getAndIncrement() + "（返回旧值，然后变 " + demo.get() + "）");
        Console.out("incrementAndGet()", demo.incrementAndGet());
        Console.out("addAndGet(5)", demo.addAndGet(5));
        Console.out("compareAndSet(17, 100)", demo.compareAndSet(17, 100));
        Console.out("当前值", demo.get());
        Console.out("updateAndGet(x -> x * 2)", demo.updateAndGet(x -> x * 2));

        Check.eq("计数精确", (long) threads * iterations, (long) counter.get());
        Check.eq("compareAndSet 成功", 100, demo.get() / 2);
    }

    private static void casLoop() {
        Console.section("8.3 手写 CAS 循环：理解原子类的内部");

        AtomicInteger value = new AtomicInteger(0);
        AtomicInteger attempts = new AtomicInteger();

        int threads = 8;
        int iterations = 20_000;
        List<Thread> ts = Threads.startTogether("ch08-cas-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                while (true) {
                    int old = value.get();
                    attempts.incrementAndGet();
                    if (value.compareAndSet(old, old + 1)) {
                        break;      // 成功就退出；失败说明别人抢先改了，重来
                    }
                }
            }
        });
        Threads.joinAll(ts);

        long expected = (long) threads * iterations;
        Console.out("期望 / 实际", expected + " / " + value.get());
        Console.out("CAS 尝试次数", attempts.get());
        Console.out("平均每次成功尝试", String.format("%.2f", attempts.get() / (double) expected));

        Console.note(
                "竞争越激烈，自旋次数越多 —— 这就是无锁结构在高并发下会“烧 CPU”的原因。",
                "平均尝试次数接近 1，说明冲突不多；如果远大于 1，就该考虑分段（LongAdder）。");

        Check.eq("CAS 循环结果正确", expected, (long) value.get());
        Check.isTrue("尝试次数不少于成功次数", attempts.get() >= expected);
    }

    private static void aba() {
        Console.section("8.4 ABA 问题：值变回去了，CAS 却看不出来");

        AtomicReference<String> plain = new AtomicReference<>("A");
        AtomicStampedReference<String> stamped = new AtomicStampedReference<>("A", 0);

        String seenPlain = plain.get();
        int seenStamp = stamped.getStamp();
        String seenStamped = stamped.getReference();

        CountDownLatch bounceDone = new CountDownLatch(1);
        CountDownLatch casDone = new CountDownLatch(1);

        Thread bouncer = Threads.start("ch08-aba-bouncer", () -> {
            plain.compareAndSet("A", "B");
            plain.compareAndSet("B", "A");      // A -> B -> A，看起来没变
            stamped.compareAndSet("A", "B", 0, 1);
            stamped.compareAndSet("B", "A", 1, 2);
            bounceDone.countDown();
            await(casDone);
        });

        await(bounceDone);
        boolean plainCas = plain.compareAndSet(seenPlain, "C");
        boolean stampedCas = stamped.compareAndSet(seenStamped, "C", seenStamp, seenStamp + 1);
        casDone.countDown();
        Threads.join(bouncer);

        Console.out("普通 CAS（A -> C）", plainCas ? "成功（没发现中间变过）" : "失败");
        Console.out("带版本号的 CAS", stampedCas ? "成功" : "失败（版本号已变）");
        Console.out("版本号现在是", stamped.getStamp());
        Console.out("当前值", stamped.getReference());

        Console.note(
                "ABA 在“链表/栈”这类结构里会造成真实的数据丢失：",
                "你以为节点没变，其实它已经被弹出又压回来了。",
                "解决：AtomicStampedReference（版本号）或 AtomicMarkableReference（布尔标记）。");

        Check.isTrue("普通 CAS 被 ABA 骗过", plainCas);
        Check.isFalse("带版本号的 CAS 识破了", stampedCas);
    }

    private static void longAdder() {
        Console.section("8.5 LongAdder：高并发计数的正确选择");

        int threads = 8;
        int iterations = 200_000;

        // 预热，让 JIT 编译
        runAdder(threads, 20_000);
        runAtomic(threads, 20_000);

        long adderMs = runOne(() -> runAdder(threads, iterations));
        long atomicMs = runOne(() -> runAtomic(threads, iterations));

        Console.out("AtomicLong 耗时", atomicMs + " ms");
        Console.out("LongAdder 耗时", adderMs + " ms");
        Console.note("数值越小越好；结果受机器负载影响，仅作趋势参考。");

        Console.note(
                "AtomicLong 所有线程争同一个 Cell，竞争激烈时大量 CAS 失败重试；",
                "LongAdder 把值拆成多个 Cell，不同线程更新不同 Cell，求和时才汇总 —— 空间换时间。",
                "缺点：sum() 不是原子的快照，不适合“读多写多且要求强一致”的场景。");

        Check.eq("两种方式结果一致", (long) threads * iterations, (long) runAtomic(threads, iterations));
        Check.eq("LongAdder 结果正确", (long) threads * iterations, (long) runAdder(threads, iterations));
    }

    private static long runAtomic(int threads, int iterations) {
        AtomicLong counter = new AtomicLong();
        List<Thread> ts = Threads.startTogether("ch08-al-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                counter.incrementAndGet();
            }
        });
        Threads.joinAll(ts);
        return counter.get();
    }

    private static long runAdder(int threads, int iterations) {
        LongAdder counter = new LongAdder();
        List<Thread> ts = Threads.startTogether("ch08-la-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                counter.increment();
            }
        });
        Threads.joinAll(ts);
        return counter.sum();
    }

    private static long runOne(Runnable action) {
        long start = System.nanoTime();
        action.run();
        return (System.nanoTime() - start) / 1_000_000;
    }

    private static void summary() {
        Console.blank();
        Console.point("CAS 是硬件原子指令，原子类靠“读-算-CAS”自旋实现无锁。");
        Console.point("单个变量用 AtomicXxx；高并发计数用 LongAdder。");
        Console.point("CAS 有 ABA 风险，用带版本号的 AtomicStampedReference。");
        Console.point("原子类只保证“单个变量”的原子性，多个变量要保持一致还得用锁。");
        Console.point("别用原子类去优化本来就很少竞争的代码，收益几乎为零。");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
