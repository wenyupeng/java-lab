package com.learn.concurrent.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 线程操作小工具，把样板代码（命名、启动、等待）收拢起来。
 *
 * <p>原则：<b>每个线程都必须有名字</b>。线上线程转储里出现一堆 "Thread-17"，
 * 等于没有信息。
 */
public final class Threads {

    private Threads() {
    }

    /** 创建并启动一个普通线程 */
    public static Thread start(String name, Runnable body) {
        Thread t = new Thread(body, name);
        t.start();
        return t;
    }

    /** 创建并启动一个守护线程：JVM 退出时不会等它 */
    public static Thread startDaemon(String name, Runnable body) {
        Thread t = new Thread(body, name);
        t.setDaemon(true);
        t.start();
        return t;
    }

    /**
     * 同时启动 count 个线程，并尽量让它们「同时起跑」：先全部就绪，再一起放行。
     * 竞态演示必须这么做，否则线程是串行起来的，根本撞不上。
     */
    public static List<Thread> startTogether(String prefix, int count, java.util.function.IntConsumer body) {
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            int id = i;
            Thread t = new Thread(() -> {
                ready.countDown();
                try {
                    go.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                body.accept(id);
            }, prefix + id);
            t.start();
            threads.add(t);
        }

        try {
            ready.await();
            go.countDown();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return threads;
    }

    /** 等待一批线程结束（最多 waitMillis，0 表示不限） */
    public static void joinAll(List<Thread> threads) {
        joinAll(threads, 0);
    }

    public static void joinAll(List<Thread> threads, long waitMillis) {
        long deadline = waitMillis <= 0 ? Long.MAX_VALUE : System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(waitMillis);
        for (Thread t : threads) {
            long left = deadline == Long.MAX_VALUE
                    ? 0
                    : TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            try {
                if (waitMillis <= 0) {
                    t.join();
                } else if (left > 0) {
                    t.join(left);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    public static void join(Thread t) {
        try {
            t.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 等待线程进入指定状态，返回是否成功（避免被调度时序干扰） */
    public static boolean awaitState(Thread t, Thread.State expected, long timeoutMillis) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (System.nanoTime() < deadline) {
            if (t.getState() == expected) {
                return true;
            }
            sleep(5);
        }
        return t.getState() == expected;
    }

    /** 睡眠，不抛受检异常；被中断时恢复中断标记并返回 */
    public static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 一行描述线程：名字[状态] */
    public static String describe(Thread t) {
        return t.getName() + "[" + t.getState() + "]";
    }

    /**
     * 给线程池用的线程工厂：统一命名，方便在线程转储里一眼认出是谁。
     * 生产环境还应该设置 UncaughtExceptionHandler。
     */
    public static java.util.concurrent.ThreadFactory factory(String prefix) {
        java.util.concurrent.atomic.AtomicInteger seq = new java.util.concurrent.atomic.AtomicInteger();
        return r -> {
            Thread t = new Thread(r, prefix + "-" + seq.incrementAndGet());
            t.setDaemon(false);
            return t;
        };
    }

    /** 打印当前线程信息，用于每章的“我们在哪条线程上” */
    public static void printCurrent(String where) {
        Thread t = Thread.currentThread();
        Console.out(where, t.getName() + " / " + t.getState() + " / 虚拟线程=" + t.isVirtual());
    }
}
