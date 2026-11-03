package com.learn.concurrent.ch04_jmm;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 第 4 章 Java 内存模型（JMM）：可见性、有序性与 happens-before。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道并发安全的三根支柱：原子性、可见性、有序性；</li>
 *   <li>能背出（并会用）happens-before 的核心几条；</li>
 *   <li>说清 volatile 到底做了什么、没做什么；</li>
 *   <li>看懂双重检查锁定（DCL）为什么必须加 volatile。</li>
 * </ol>
 */
public final class Ch04Jmm {

    /** 非 volatile 标志：工作线程可能一直看到旧值 */
    private static final class Spinning {
        boolean running = true;          // 故意不加 volatile
        volatile boolean brake = false;  // 仅用于 Demo 兜底，正常路径用不到
        long spins;
    }

    private Ch04Jmm() {
    }

    public static void run() {
        Console.chapter(4, "Java 内存模型 —— volatile、happens-before 与 DCL");

        threePillars();
        happensBefore();
        volatileSemantics();
        visibilityExperiment();
        volatilePublication();
        doubleCheckedLocking();
        finalSemantics();
        summary();
    }

    private static void threePillars() {
        Console.section("4.1 并发安全的三根支柱");

        Console.table(
                new String[]{"性质", "破坏它的写法", "修复手段"},
                List.of(
                        new String[]{"原子性", "i++、check-then-act", "synchronized / 原子类"},
                        new String[]{"可见性", "普通变量跨线程读写", "volatile / synchronized / final"},
                        new String[]{"有序性", "编译器/CPU 重排序", "volatile / synchronized / final"}
                ));

        Console.note(
                "前两章解决的是原子性。这一章解决另外两个：",
                "  可见性：一个线程的写，另一个线程什么时候能看见；",
                "  有序性：代码看起来的顺序，和实际执行的顺序可能不一样。",
                "",
                "JMM 用 happens-before 这一套规则，来定义“什么时候保证可见”。");
    }

    private static void happensBefore() {
        Console.section("4.2 happens-before：唯一需要背的规则");

        Console.note(
                "如果 A happens-before B，那么 A 的结果对 B 一定可见，且 A 排在 B 之前。",
                "注意：这是“保证可见”的规则，不是说 CPU 真的按这个顺序执行。");

        Console.table(
                new String[]{"规则", "内容", "典型场景"},
                List.of(
                        new String[]{"1 程序顺序", "同一线程内，前面的写对后面的读可见", "单线程天然安全"},
                        new String[]{"2 监视器锁", "解锁 hb 后续对同一锁的加锁", "synchronized"},
                        new String[]{"3 volatile", "volatile 写 hb 后续对同一变量的读", "状态标志"},
                        new String[]{"4 线程启动", "start() hb 新线程中的任何操作", "把参数传进线程"},
                        new String[]{"5 线程终止", "线程中的操作 hb 其他线程从 join() 返回", "join 后读结果"},
                        new String[]{"6 中断", "interrupt() hb 被中断线程检测到中断", "取消机制"},
                        new String[]{"7 传递性", "A hb B 且 B hb C，则 A hb C", "组合使用"},
                        new String[]{"8 默认值", "对象初始化 hb 任何线程读它的字段", "final 字段语义"}
                ));

        Console.point("记住一句：所有“安全发布”的手段，本质上都是在建立一条 happens-before 边。");
    }

    private static void volatileSemantics() {
        Console.section("4.3 volatile 的两层语义");

        Console.note(
                "语义一（可见性）：对 volatile 变量的写，会立刻刷到主内存；读会直接从主内存读。",
                "语义二（有序性）：volatile 读写前后会插入内存屏障，禁止特定重排序。",
                "",
                "但它【不保证原子性】—— 第 2 章已经验证过：volatile int 的 ++ 照样丢。");

        Console.table(
                new String[]{"场景", "用 volatile 够吗"},
                List.of(
                        new String[]{"状态标志（true/false）", "够"},
                        new String[]{"一次性的安全发布（初始化后置 true）", "够"},
                        new String[]{"计数器 ++", "不够，要用原子类或锁"},
                        new String[]{"多个变量要保持一致", "不够，要用锁"},
                        new String[]{"check-then-act", "不够，要用锁或原子操作"}
                ));
    }

    private static void visibilityExperiment() {
        Console.section("4.4 可见性实验：能不能复现“看到旧值”？");

        Spinning shared = new Spinning();
        Thread spinner = new Thread(() -> {
            while (shared.running && !shared.brake) {
                shared.spins++;              // 让循环有副作用，JIT 更可能优化
            }
        }, "ch04-spinner");
        spinner.setDaemon(true);
        spinner.start();

        Threads.sleep(200);                  // 给 JIT 一点时间编译热点循环
        shared.running = false;
        Threads.sleep(200);

        boolean stillSpinning = spinner.isAlive();
        long spins = shared.spins;
        shared.brake = true;                 // 兜底：避免 Demo 卡死
        Threads.joinAll(List.of(spinner), 2000);

        Console.out("把 running 置为 false 之后 200ms", stillSpinning ? "线程还在自旋" : "线程已经退出");
        Console.out("自旋次数", spins);

        if (stillSpinning) {
            Console.warn("复现成功：工作线程一直没看到 running = false，只能靠兜底标志停下。");
        } else {
            Console.warn("本次没有复现 —— 这恰恰是可见性 bug 最可怕的地方：它不一定发生。");
            Console.note(
                    "x86 的缓存一致性协议、以及 JIT 是否真的把读提升到循环外，都会影响结果。",
                    "但 JMM 允许编译器这么做，所以这是“合法但错误”的行为。",
                    "换个 JVM、换个 CPU、换个负载，它就可能出现。");
        }

        Console.blank();
        Console.point("对照实验：volatile 版本一定能在有限时间内退出");
        AtomicReference<Boolean> stopped = new AtomicReference<>(false);
        Thread vs = new Thread(() -> {
            while (!stopped.get()) {
                Thread.onSpinWait();
            }
        }, "ch04-volatile-spin");
        vs.start();
        Threads.sleep(100);
        stopped.set(true);
        Threads.joinAll(List.of(vs), 2000);

        Console.out("volatile 版是否退出", !vs.isAlive());
        Check.isFalse("volatile 版不会卡住", vs.isAlive());
    }

    private static void volatilePublication() {
        Console.section("4.5 用 volatile 做安全发布");

        DataHolder holder = new DataHolder();
        CountDownLatch ready = new CountDownLatch(1);
        AtomicReference<Integer> seen = new AtomicReference<>();

        Thread reader = Threads.start("ch04-reader", () -> {
            try {
                ready.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            // volatile 读：一旦看到 ready=true，就一定能看到 data 的写入
            while (!holder.ready) {
                Thread.onSpinWait();
            }
            seen.set(holder.data);
        });

        Threads.sleep(50);
        holder.data = 42;      // 普通写
        holder.ready = true;   // volatile 写：把前面的写“发布”出去
        ready.countDown();

        Threads.joinAll(List.of(reader), 2000);
        Console.out("reader 读到的 data", seen.get());
        Console.note(
                "data 是普通变量，但它写在 volatile 写之前，所以对读到 ready=true 的线程可见。",
                "这就是“一次写、多次读”的发布模式 —— 也是 DCL 单例能成立的基础。");

        Check.eq("reader 一定能看到 42", 42, seen.get());
    }

    private static final class DataHolder {
        int data;              // 普通字段
        volatile boolean ready; // volatile 发布标志
    }

    private static void doubleCheckedLocking() {
        Console.section("4.6 双重检查锁定：为什么 instance 必须 volatile");

        Console.note(
                "instance = new Singleton() 并不是一步，它至少包含：",
                "  1) 分配内存",
                "  2) 调用构造器初始化对象",
                "  3) 把引用赋给 instance",
                "没有 volatile 时，2 和 3 可能被重排成 3 → 2：",
                "另一个线程可能看到一个“非 null 但还没初始化完”的对象，然后拿它去用。");

        int threads = 32;
        AtomicInteger constructions = new AtomicInteger();
        CountDownLatch go = new CountDownLatch(1);
        Set<Singleton> instances = ConcurrentHashMap.newKeySet();

        List<Thread> ts = Threads.startTogether("ch04-dcl-", threads, id -> {
            try {
                go.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            instances.add(Singleton.getInstance(constructions));
        });
        go.countDown();
        Threads.joinAll(ts);

        Console.out("32 个线程拿到的不同实例数", instances.size());
        Console.out("构造器执行次数", constructions.get());

        Console.note(
                "volatile 保证了：3 一定在 2 之后完成（禁止重排序），并且对其他线程可见。",
                "更简单的写法：静态内部类持有者（利用类加载的线程安全），或者干脆用枚举单例。");

        Check.eq("只构造一次", 1, constructions.get());
        Check.eq("所有线程拿到同一个实例", 1, instances.size());

        Console.blank();
        Console.out("静态内部类单例", HolderSingleton.getInstance());
        Console.out("枚举单例", EnumSingleton.INSTANCE);
        Check.isTrue("静态内部类单例可用", HolderSingleton.getInstance() == HolderSingleton.getInstance());
    }

    /** 正确的 DCL：instance 必须是 volatile */
    private static final class Singleton {
        private static volatile Singleton instance;

        private Singleton() {
        }

        static Singleton getInstance(AtomicInteger constructions) {
            Singleton local = instance;
            if (local == null) {
                synchronized (Singleton.class) {
                    local = instance;
                    if (local == null) {
                        local = new Singleton();
                        constructions.incrementAndGet();
                        instance = local;
                    }
                }
            }
            return local;
        }
    }

    /** 推荐写法：延迟初始化 + 线程安全，且不需要 volatile */
    private static final class HolderSingleton {
        private HolderSingleton() {
        }

        private static final class Holder {
            static final HolderSingleton INSTANCE = new HolderSingleton();
        }

        static HolderSingleton getInstance() {
            return Holder.INSTANCE;
        }
    }

    private enum EnumSingleton {
        INSTANCE;

        EnumSingleton() {
        }
    }

    private static void finalSemantics() {
        Console.section("4.7 final 字段的特殊语义");

        Point p = Point.ORIGIN;
        Console.out("静态 final 对象", p);
        Console.out("读到的坐标", p.x + "," + p.y);

        Console.note(
                "final 字段有一条额外保证：只要对象在构造期间没有“this 逃逸”，",
                "那么所有线程都能看到 final 字段的正确初始化值，哪怕没有同步。",
                "这就是为什么不可变对象（全 final 字段）可以自由共享 —— 第 5 章展开。",
                "",
                "反过来说：构造器里把 this 传给别的线程（比如注册监听器、启动线程），",
                "就可能让别的线程看到“初始化了一半”的对象。");

        Check.eq("final 字段值正确", 3, p.x);
        Check.eq("坐标不可变", 4, p.y);
    }

    private static final class Point {
        static final Point ORIGIN = new Point(3, 4);

        final int x;
        final int y;

        Point(int x, int y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public String toString() {
            return "Point(" + x + ", " + y + ")";
        }
    }

    private static void summary() {
        Console.blank();
        Console.point("JMM 用 happens-before 定义可见性；记不住细节就记：锁、volatile、start、join、final。");
        Console.point("volatile = 可见性 + 禁止重排序，但不保证原子性。");
        Console.point("DCL 的 instance 必须 volatile；更推荐静态内部类或枚举。");
        Console.point("final 字段 + 不逃逸 = 免费线程安全，这是不可变对象的基础。");
        Console.point("可见性 bug 不一定能复现，所以不能靠“我测了没问题”来证明安全。");
    }
}
