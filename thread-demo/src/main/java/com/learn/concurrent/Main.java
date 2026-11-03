package com.learn.concurrent;

import com.learn.concurrent.ch01_basics.Ch01Basics;
import com.learn.concurrent.ch02_race.Ch02Race;
import com.learn.concurrent.ch03_synchronized.Ch03Synchronized;
import com.learn.concurrent.ch04_jmm.Ch04Jmm;
import com.learn.concurrent.ch05_immutable.Ch05Immutable;
import com.learn.concurrent.ch06_locks.Ch06Locks;
import com.learn.concurrent.ch07_deadlock.Ch07Deadlock;
import com.learn.concurrent.ch08_atomics.Ch08Atomics;
import com.learn.concurrent.ch09_collections.Ch09Collections;
import com.learn.concurrent.ch10_synchronizers.Ch10Synchronizers;
import com.learn.concurrent.ch11_pool.Ch11ThreadPool;
import com.learn.concurrent.ch12_future.Ch12Future;
import com.learn.concurrent.ch13_virtual.Ch13Virtual;
import com.learn.concurrent.ch14_forkjoin.Ch14ForkJoin;
import com.learn.concurrent.ch15_performance.Ch15Performance;
import com.learn.concurrent.ch16_patterns.Ch16Patterns;
import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;

import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;
import java.util.List;
import java.util.concurrent.ForkJoinPool;

/**
 * 入口：按章节运行 Demo。
 *
 * <pre>
 *   java com.learn.concurrent.Main        // 全部章节
 *   java com.learn.concurrent.Main 7      // 只跑第 7 章
 *   java com.learn.concurrent.Main list   // 列出章节
 * </pre>
 */
public final class Main {

    private record Entry(int no, String title, Runnable body) {
    }

    private static final List<Entry> CHAPTERS = List.of(
            new Entry(1, "线程基础 —— 创建、六种状态、join 与 interrupt", Ch01Basics::run),
            new Entry(2, "竞态条件 —— i++ 为什么不是原子的", Ch02Race::run),
            new Entry(3, "synchronized —— 锁的到底是什么", Ch03Synchronized::run),
            new Entry(4, "Java 内存模型 —— volatile、happens-before 与 DCL", Ch04Jmm::run),
            new Entry(5, "不可变对象与 ThreadLocal —— 不共享，就不用同步", Ch05Immutable::run),
            new Entry(6, "Lock 体系 —— 可中断、可超时、可多条件", Ch06Locks::run),
            new Entry(7, "死锁与活性 —— 程序没崩，但永远走不动", Ch07Deadlock::run),
            new Entry(8, "原子类与 CAS —— 无锁的代价与收益", Ch08Atomics::run),
            new Entry(9, "并发容器 —— ConcurrentHashMap / COW / BlockingQueue", Ch09Collections::run),
            new Entry(10, "同步器 —— CountDownLatch / CyclicBarrier / Semaphore", Ch10Synchronizers::run),
            new Entry(11, "线程池 —— 七个参数、四种拒绝策略与优雅关闭", Ch11ThreadPool::run),
            new Entry(12, "Future 与 CompletableFuture —— 异步编排", Ch12Future::run),
            new Entry(13, "虚拟线程 —— 让阻塞式代码重新变得划算", Ch13Virtual::run),
            new Entry(14, "ForkJoin 与并行流 —— 分治、工作窃取与陷阱", Ch14ForkJoin::run),
            new Entry(15, "性能与诊断 —— 怎么量、怎么看、怎么定位", Ch15Performance::run),
            new Entry(16, "并发设计模式与 20 条自查清单", Ch16Patterns::run)
    );

    private Main() {
    }

    public static void main(String[] args) {
        List<Entry> selected = select(args);
        if (selected == null) {
            return;
        }

        banner();
        int broken = 0;
        for (Entry entry : selected) {
            long start = System.nanoTime();
            try {
                entry.body().run();
            } catch (RuntimeException | Error e) {
                broken++;
                System.out.println();
                System.out.println("  !!! 第 " + entry.no() + " 章运行失败：" + e);
                e.printStackTrace(System.out);
            }
            long millis = (System.nanoTime() - start) / 1_000_000;
            System.out.printf("%n  [第 %02d 章结束，用时 %d ms]%n", entry.no(), millis);
        }

        boolean allChecksPassed = Check.report();
        Console.blank();
        System.out.println("  提示：单独运行某一章  ->  .\\run.ps1 <章节号>");
        Console.blank();

        if (broken > 0 || !allChecksPassed) {
            System.exit(1);
        }
    }

    private static List<Entry> select(String[] args) {
        if (args.length == 0) {
            return CHAPTERS;
        }
        String arg = args[0].trim();
        switch (arg) {
            case "list", "-l", "--list" -> {
                listChapters();
                return null;
            }
            case "help", "-h", "--help" -> {
                usage();
                return null;
            }
            case "all", "ALL" -> {
                return CHAPTERS;
            }
            default -> {
                // fall through
            }
        }
        try {
            int no = Integer.parseInt(arg);
            for (Entry e : CHAPTERS) {
                if (e.no() == no) {
                    return List.of(e);
                }
            }
            System.out.println("没有第 " + no + " 章。");
            listChapters();
            return null;
        } catch (NumberFormatException e) {
            usage();
            return null;
        }
    }

    private static void listChapters() {
        System.out.println();
        System.out.println("  本 Demo 一共 " + CHAPTERS.size() + " 章：");
        for (Entry e : CHAPTERS) {
            System.out.printf("   %2d. %s%n", e.no(), e.title());
        }
        System.out.println();
    }

    private static void usage() {
        System.out.println();
        System.out.println("  用法：");
        System.out.println("    .\\run.ps1           运行全部章节");
        System.out.println("    .\\run.ps1 7         只运行第 7 章");
        System.out.println("    .\\run.ps1 list      列出所有章节");
        System.out.println();
        System.out.println("  等价的手工命令：");
        System.out.println("    javac --release 21 -encoding UTF-8 -d target/classes (所有 .java)");
        System.out.println("    java -cp target/classes com.learn.concurrent.Main 7");
        System.out.println();
    }

    private static void banner() {
        String bar = "=".repeat(78);
        System.out.println();
        System.out.println(bar);
        System.out.println("  Java 并发编程完全指南 · 可运行 Demo");
        System.out.println(bar);
        Console.out("JDK", System.getProperty("java.version") + " / " + System.getProperty("java.vendor"));
        Console.out("操作系统", System.getProperty("os.name") + " / " + System.getProperty("os.arch"));
        Console.out("CPU 核心", Runtime.getRuntime().availableProcessors());
        Console.out("最大堆", Runtime.getRuntime().maxMemory() / 1024 / 1024 + " MB");
        Console.out("公共 ForkJoin 并行度", ForkJoinPool.commonPool().getParallelism());
        Console.out("当前线程", Thread.currentThread().getName());
        RuntimeMXBean rt = ManagementFactory.getRuntimeMXBean();
        Console.out("JVM 启动参数", rt.getInputArguments().isEmpty() ? "(无)" : rt.getInputArguments());
        Console.note("并发行为受 CPU 核数、JVM 版本、操作系统调度影响；本 Demo 的断言都留了余量。");
    }
}
