package com.learn.concurrent.ch05_immutable;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 第 5 章 不可变对象与线程封闭：不共享，就不用同步。
 *
 * <p>学习目标：
 * <ol>
 *   <li>写出一个真正不可变的类，并知道它为什么天生线程安全；</li>
 *   <li>会用 record 表达值对象；</li>
 *   <li>会用 ThreadLocal 做“线程封闭”，并踩一次线程池复用的污染坑；</li>
 *   <li>理解“栈封闭”为什么天然安全。</li>
 * </ol>
 */
public final class Ch05Immutable {

    /** 不可变值对象：final 字段、无 setter、所有操作返回新对象 */
    record Money(long cents, String currency) {
        Money {
            if (cents < 0) {
                throw new IllegalArgumentException("金额不能为负");
            }
        }

        Money plus(Money other) {
            if (!currency.equals(other.currency)) {
                throw new IllegalArgumentException("币种不同");
            }
            return new Money(cents + other.cents, currency);
        }

        @Override
        public String toString() {
            return String.format("%.2f %s", cents / 100.0, currency);
        }
    }

    private Ch05Immutable() {
    }

    public static void run() {
        Console.chapter(5, "不可变对象与 ThreadLocal —— 不共享，就不用同步");

        immutable();
        shareSafely();
        threadLocal();
        threadLocalLeak();
        inheritable();
        stackConfinement();
        summary();
    }

    private static void immutable() {
        Console.section("5.1 什么才算真正不可变");

        Money a = new Money(1999, "CNY");
        Money b = a.plus(new Money(1, "CNY"));
        Money c = new Money(2000, "CNY");

        Console.out("a", a);
        Console.out("a + 1 分", b);
        Console.out("b 与新建的 2000 分相等", b.equals(c));
        Console.out("a 被改变了吗", !a.equals(b));

        Console.table(
                new String[]{"条件", "本例是否满足"},
                List.of(
                        new String[]{"类是 final（防止子类破坏）", "record 隐式 final"},
                        new String[]{"所有字段 final", "是"},
                        new String[]{"不提供修改方法", "是，plus 返回新对象"},
                        new String[]{"构造期间 this 不逃逸", "是"},
                        new String[]{"持有可变对象时做防御性拷贝", "本例只有基本类型/String"}
                ));

        Console.note(
                "一旦对象不可变，“怎么安全发布”“要不要加锁”这些问题直接消失：",
                "所有线程看到的内容永远一样，也不需要 happens-before。",
                "String、Integer、LocalDate、BigDecimal 都是这个套路。");

        Check.eq("plus 返回新对象", "20.00 CNY", b.toString());
        Check.eq("原对象不变", "19.99 CNY", a.toString());
        Check.thrown("构造器做校验", IllegalArgumentException.class, () -> new Money(-1, "CNY"));
    }

    private static void shareSafely() {
        Console.section("5.2 不可变对象可以随便共享");

        Money base = new Money(10_000, "CNY");
        Set<Money> results = ConcurrentHashMap.newKeySet();
        int threads = 8;
        int iterations = 1000;

        List<Thread> ts = Threads.startTogether("ch05-share-", threads, id -> {
            Money local = base;
            for (int i = 0; i < iterations; i++) {
                local = local.plus(new Money(1, "CNY"));
            }
            results.add(local);
        });
        Threads.joinAll(ts);

        Console.out("8 个线程各自累加 1000 分后的不同结果数", results.size());
        Console.out("结果", results.iterator().next());
        Console.out("base 仍然是", base);

        Console.note(
                "每个线程拿到的 local 都是自己的新对象，互不干扰，全程没有一行同步代码。",
                "这就是“不可变 + 线程封闭”的威力：把共享问题变成不共享问题。");

        Check.eq("所有线程算出的结果一致", 1, results.size());
        Check.eq("base 没有被改", "100.00 CNY", base.toString());
    }

    private static void threadLocal() {
        Console.section("5.3 ThreadLocal：每个线程一份副本");

        ThreadLocal<Integer> counter = ThreadLocal.withInitial(() -> 0);
        int threads = 8;
        int iterations = 1000;
        int[] results = new int[threads];

        List<Thread> ts = Threads.startTogether("ch05-tl-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                counter.set(counter.get() + 1);
            }
            results[id] = counter.get();
            counter.remove();     // 用完就清，避免污染线程池
        });
        Threads.joinAll(ts);

        int total = 0;
        boolean allCorrect = true;
        for (int r : results) {
            total += r;
            allCorrect &= (r == iterations);
        }
        Console.out("每个线程的计数", java.util.Arrays.toString(results));
        Console.out("合计", total);

        Console.note(
                "8 个线程共享同一个 ThreadLocal 对象，却各有一份独立的值 —— ",
                "因为值实际存在 Thread 对象的 ThreadLocalMap 里，key 是 ThreadLocal 本身。",
                "这就是“线程封闭”：把共享状态变成线程私有状态。");
        Console.warn("ThreadLocal 不是用来“传参”的，它适合存：用户上下文、事务连接、格式化器。");

        Check.isTrue("每个线程都是 1000", allCorrect);
        Check.eq("合计 8000", 8000, total);
    }

    private static void threadLocalLeak() {
        Console.section("5.4 线程池 + ThreadLocal = 污染与内存泄漏");

        ThreadLocal<String> context = new ThreadLocal<>();
        ExecutorService pool = Executors.newSingleThreadExecutor(Threads.factory("ch05-pool"));

        try {
            String task1 = pool.submit(() -> {
                context.set("任务1 的用户");
                return context.get();
            }).get();

            String task2 = pool.submit(() -> "任务2 看到: " + context.get()).get();

            pool.submit(() -> {
                context.set("任务3");
                context.remove();          // 正确做法：用完必须 remove
            }).get();

            String task3 = pool.submit(() -> "任务4 看到: " + context.get()).get();

            Console.out("任务1", task1);
            Console.out("任务2（同一个 worker 线程）", task2);
            Console.out("任务4（remove 之后）", task3);

            Console.note(
                    "单线程池只有 1 个 worker，任务 1 和任务 2 跑在同一条线程上。",
                    "任务 1 没有 remove，于是它的 ThreadLocal 值被任务 2 看到了 —— 数据串号。",
                    "更糟的是：worker 长期存活，ThreadLocalMap 的 key 是弱引用、value 是强引用，",
                    "key 被回收后 value 还挂着，直到线程结束 —— 这就是常见的内存泄漏。");
            Console.warn("规则：线程池里的 ThreadLocal，必须在 finally 里 remove()。");

            Check.eq("发生了上下文污染", "任务2 看到: 任务1 的用户", task2);
            Check.eq("remove 之后干净了", "任务4 看到: null", task3);
        } catch (Exception e) {
            Console.err("演示失败: " + e);
        } finally {
            pool.shutdownNow();
        }
    }

    private static void inheritable() {
        Console.section("5.5 InheritableThreadLocal：子线程继承父线程的值");

        InheritableThreadLocal<String> ctx = new InheritableThreadLocal<>();
        ctx.set("父线程的值");

        java.util.concurrent.atomic.AtomicReference<String> childSees = new java.util.concurrent.atomic.AtomicReference<>();
        Thread child = Threads.start("ch05-child", () -> childSees.set(ctx.get()));
        Threads.join(child);

        Console.out("子线程读到", childSees.get());
        Console.note(
                "值是在“创建子线程”那一刻拷贝的，之后父线程再改，子线程看不到。",
                "线程池里的线程是复用的，所以 InheritableThreadLocal 在线程池场景基本失效，",
                "需要传递上下文请用显式的参数，或 TransmittableThreadLocal 这类方案。");

        Check.eq("子线程继承了父线程的值", "父线程的值", childSees.get());
    }

    private static void stackConfinement() {
        Console.section("5.6 栈封闭：局部变量天然线程安全");

        int[] results = new int[4];
        List<Thread> ts = Threads.startTogether("ch05-stack-", 4, id -> {
            int local = 0;                 // 局部变量，每个线程一份
            for (int i = 0; i < 100_000; i++) {
                local++;
            }
            results[id] = local;
        });
        Threads.joinAll(ts);

        Console.out("四个线程的局部变量结果", java.util.Arrays.toString(results));
        Console.note(
                "局部变量存在每个线程自己的栈帧里，不存在共享，所以永远不需要同步。",
                "注意：如果局部变量引用了一个共享对象（比如把 map 传进来），",
                "那共享的仍然是堆上的那个对象 —— 封闭的是“引用”，不是“对象”。");

        Check.eq("全部正确", "[100000, 100000, 100000, 100000]", java.util.Arrays.toString(results));
    }

    private static void summary() {
        Console.blank();
        Console.point("不可变对象：final 类 + final 字段 + 无修改方法 + this 不逃逸。");
        Console.point("不可变对象可以自由共享，不需要任何同步。");
        Console.point("ThreadLocal 把共享状态变成线程私有，但线程池里必须 remove。");
        Console.point("栈封闭是最便宜的线程安全：能用局部变量就别用字段。");
    }
}
