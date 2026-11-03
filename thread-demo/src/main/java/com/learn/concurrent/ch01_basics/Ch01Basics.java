package com.learn.concurrent.ch01_basics;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 第 1 章 线程基础：创建、生命周期、join、interrupt、daemon。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道 {@code start()} 和 {@code run()} 的区别（一个开新线程，一个只是普通方法调用）；</li>
 *   <li>能说清六种线程状态，并知道它们分别由什么操作触发；</li>
 *   <li>会用 join 表达“等待它结束”，用 interrupt 表达“请你停下”；</li>
 *   <li>知道守护线程不会阻止 JVM 退出。</li>
 * </ol>
 */
public final class Ch01Basics {

    private Ch01Basics() {
    }

    public static void run() {
        Console.chapter(1, "线程基础 —— 创建、六种状态、join 与 interrupt");

        concept();
        create();
        startVsRun();
        states();
        join();
        interrupt();
        daemon();
        uncaught();
        summary();
    }

    private static void concept() {
        Console.section("1.1 进程与线程");

        Console.note(
                "进程：操作系统分配资源的最小单位（独立地址空间）。",
                "线程：CPU 调度的最小单位，共享进程的堆和方法区，各自有独立的栈和程序计数器。",
                "",
                "所以线程之间共享对象很容易 —— 这正是并发的力量，也是所有 bug 的来源。",
                "每个线程有自己的栈，所以局部变量天然安全；共享的是堆上的对象。");

        Threads.printCurrent("当前线程");
        Console.out("CPU 核心数", Runtime.getRuntime().availableProcessors());
        Console.out("ForkJoin 公共池并行度", java.util.concurrent.ForkJoinPool.commonPool().getParallelism());
    }

    private static void create() {
        Console.section("1.2 四种创建方式");

        // 1) 继承 Thread
        class Worker extends Thread {
            Worker() {
                super("ch01-extends");
            }

            @Override
            public void run() {
                Console.out("继承 Thread", Thread.currentThread().getName());
            }
        }
        Worker w = new Worker();
        w.start();
        Threads.join(w);

        // 2) 实现 Runnable
        Runnable task = () -> Console.out("实现 Runnable", Thread.currentThread().getName());
        Thread t2 = new Thread(task, "ch01-runnable");
        t2.start();
        Threads.join(t2);

        // 3) Thread.ofPlatform()：JDK 19+ 的流式构建器，可以顺手设名字、优先级、是否守护
        Thread t3 = Thread.ofPlatform()
                .name("ch01-builder")
                .daemon(false)
                .uncaughtExceptionHandler((th, e) -> Console.out("未捕获异常", e))
                .start(() -> Console.out("Thread.ofPlatform()", Thread.currentThread().getName()));
        Threads.join(t3);

        // 4) lambda + 命名
        Thread t4 = new Thread(() -> Console.out("lambda", Thread.currentThread().getName()), "ch01-lambda");
        t4.start();
        Threads.join(t4);

        Console.note(
                "推荐写法：Thread.ofPlatform().name(...).start(task)，名字一定要给。",
                "生产代码里更推荐用线程池（第 11 章），而不是自己 new Thread。");

        Check.eq("继承 Thread 的名字", "ch01-extends", w.getName());
        Check.eq("ofPlatform 的名字", "ch01-builder", t3.getName());
    }

    private static void startVsRun() {
        Console.section("1.3 start() 与 run()：最容易搞混的一对");

        AtomicReference<String> viaRun = new AtomicReference<>();
        AtomicReference<String> viaStart = new AtomicReference<>();

        Thread t = new Thread(() -> viaStart.set(Thread.currentThread().getName()), "ch01-new-thread");
        t.run();          // 直接调用 run()：就是一个普通方法，跑在当前线程
        viaRun.set(Thread.currentThread().getName());
        t.start();        // 调用 start()：由 JVM 创建新线程，再在新线程里执行 run()
        Threads.join(t);

        Console.out("t.run() 执行的线程", viaRun.get());
        Console.out("t.start() 执行的线程", viaStart.get());

        Console.note(
                "start() 只能调用一次；第二次会抛 IllegalStateException。",
                "它做三件事：检查状态、创建/启动系统线程、让新线程回调 run()。");
        Check.eq("run() 跑在调用者线程", "main", viaRun.get());
        Check.eq("start() 跑在新线程", "ch01-new-thread", viaStart.get());
        Check.thrown("重复 start() 会抛异常", IllegalThreadStateException.class, t::start);
    }

    private static void states() {
        Console.section("1.4 六种状态：NEW / RUNNABLE / BLOCKED / WAITING / TIMED_WAITING / TERMINATED");

        Thread fresh = new Thread(() -> {
        }, "ch01-new");
        Console.out("① 还没 start", fresh.getState());

        AtomicReference<Thread.State> running = new AtomicReference<>();
        Thread runner = Threads.start("ch01-runnable", () -> running.set(Thread.currentThread().getState()));
        Threads.join(runner);
        Console.out("② 正在跑", running.get());

        // BLOCKED：等 monitor 锁
        Object lock = new Object();
        CountDownLatch holderIn = new CountDownLatch(1);
        Thread holder = Threads.start("ch01-holder", () -> {
            synchronized (lock) {
                holderIn.countDown();
                Threads.sleep(400);
            }
        });
        try {
            holderIn.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Thread blocked = Threads.start("ch01-blocked", () -> {
            synchronized (lock) {
                // 拿到锁就立刻退出
            }
        });
        Threads.awaitState(blocked, Thread.State.BLOCKED, 1000);
        Thread.State blockedState = blocked.getState();
        Console.out("③ 等锁（synchronized）", blockedState);

        // WAITING：无超时的等待
        CountDownLatch gate = new CountDownLatch(1);
        Thread waiting = Threads.start("ch01-waiting", () -> {
            try {
                gate.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        Threads.awaitState(waiting, Thread.State.WAITING, 1000);
        Thread.State waitingState = waiting.getState();
        Console.out("④ 无超时等待（await/join/park）", waitingState);
        gate.countDown();

        // TIMED_WAITING：带超时的等待
        Thread sleeping = Threads.start("ch01-timed", () -> Threads.sleep(2000));
        Threads.awaitState(sleeping, Thread.State.TIMED_WAITING, 1000);
        Thread.State sleepingState = sleeping.getState();
        Console.out("⑤ 带超时等待（sleep/wait(n)）", sleepingState);
        sleeping.interrupt();

        Threads.joinAll(List.of(holder, blocked, waiting, sleeping));
        Console.out("⑥ 已结束", sleeping.getState());

        Console.table(
                new String[]{"状态", "含义", "典型触发"},
                List.of(
                        new String[]{"NEW", "创建了但还没 start", "new Thread()"},
                        new String[]{"RUNNABLE", "可运行（可能在跑，也可能在等 CPU）", "start() 之后"},
                        new String[]{"BLOCKED", "等 monitor 锁", "synchronized 竞争"},
                        new String[]{"WAITING", "无限期等待别人唤醒", "wait()/join()/park()"},
                        new String[]{"TIMED_WAITING", "等一段时间或别人唤醒", "sleep(n)/wait(n)/join(n)"},
                        new String[]{"TERMINATED", "run() 执行完毕", "正常返回或抛异常"}
                ));

        Console.warn("注意 RUNNABLE 不等于“正在 CPU 上跑”，它只是“可运行”，由操作系统调度。");
        Check.eq("NEW", Thread.State.NEW, fresh.getState());
        Check.eq("RUNNABLE", Thread.State.RUNNABLE, running.get());
        Check.eq("BLOCKED", Thread.State.BLOCKED, blockedState);
        Check.eq("WAITING", Thread.State.WAITING, waitingState);
        Check.eq("TIMED_WAITING", Thread.State.TIMED_WAITING, sleepingState);
        Check.eq("TERMINATED", Thread.State.TERMINATED, sleeping.getState());
    }

    private static void join() {
        Console.section("1.5 join：把并发重新变回串行");

        long start = System.nanoTime();
        List<Thread> threads = List.of(
                Threads.start("ch01-slow-300", () -> Threads.sleep(300)),
                Threads.start("ch01-fast-100", () -> Threads.sleep(100)),
                Threads.start("ch01-mid-200", () -> Threads.sleep(200))
        );
        Console.out("三个线程几乎同时启动，主线程立刻往下走", Threads.describe(Thread.currentThread()));

        Threads.joinAll(threads);
        long elapsed = (System.nanoTime() - start) / 1_000_000;
        Console.out("join 全部返回后的耗时", elapsed + " ms");

        Console.note(
                "三个线程各自睡 100/200/300 ms，但因为并行，join 全部返回只花了约 300 ms，",
                "而不是 600 ms —— 这就是并发；join 保证了“它们都结束了”。",
                "join 还有一个隐藏作用：建立 happens-before，join 返回后能看到线程里的所有写入。");

        Check.isTrue("总耗时接近最慢的那个，而不是累加", elapsed < 600);
        Check.eq("join 后线程都已结束", Thread.State.TERMINATED, threads.get(0).getState());
    }

    private static void interrupt() {
        Console.section("1.6 interrupt：协作式取消，不是强杀");

        AtomicReference<String> caught = new AtomicReference<>();
        Thread sleeper = Threads.start("ch01-sleeper", () -> {
            try {
                Thread.sleep(10_000);
            } catch (InterruptedException e) {
                caught.set("sleep 被中断：" + e.getClass().getSimpleName());
            }
        });
        Threads.sleep(100);
        Console.out("sleep 中的状态", sleeper.getState());
        sleeper.interrupt();
        Threads.join(sleeper);
        Console.out("中断结果", caught.get());

        AtomicBoolean loopExited = new AtomicBoolean(false);
        Thread loop = Threads.start("ch01-loop", () -> {
            while (!Thread.currentThread().isInterrupted()) {
                Thread.onSpinWait(); // 模拟一段计算
            }
            loopExited.set(true);
        });
        Threads.sleep(50);
        loop.interrupt();
        Threads.join(loop);
        Console.out("自旋线程被中断后是否退出", loopExited.get());

        Thread stubborn = Threads.start("ch01-stubborn", () -> {
            long until = System.nanoTime() + 200_000_000L;
            while (System.nanoTime() < until) {
                // 完全无视中断标记
            }
            Console.out("无视中断的线程", "自己跑完了，没人能阻止它");
        });
        stubborn.interrupt();
        Threads.join(stubborn);

        Console.note(
                "interrupt() 只是把中断标记置为 true，并唤醒阻塞中的线程（让它抛 InterruptedException）。",
                "线程如果不检查、不响应，就停不下来 —— 所以叫“协作式”。",
                "Thread.stop() 已被废弃：它会破坏对象一致性，永远不要用。");
        Console.warn("catch InterruptedException 之后要么继续抛，要么 restore：Thread.currentThread().interrupt()。");

        Check.eq("sleep 被中断", true, caught.get() != null);
        Check.isTrue("自旋线程检测到中断并退出", loopExited.get());
        Check.eq("被中断的线程最终结束", Thread.State.TERMINATED, sleeper.getState());
    }

    private static void daemon() {
        Console.section("1.7 守护线程：不会阻止 JVM 退出");

        Thread daemon = Threads.startDaemon("ch01-daemon", () -> Threads.sleep(10_000));
        Threads.sleep(50);

        Console.out("isDaemon", daemon.isDaemon());
        Console.out("isAlive", daemon.isAlive());
        Console.note(
                "守护线程适合做“后台辅助”：GC、监控上报、心跳。",
                "当所有非守护线程结束时，JVM 直接退出，不会等守护线程跑完。",
                "反过来：main 结束后，非守护线程会继续跑，JVM 不退出。");

        daemon.interrupt();
        Threads.join(daemon);
        Check.eq("isDaemon", true, daemon.isDaemon());
        Check.eq("isAlive 最终为 false", false, daemon.isAlive());
    }

    private static void uncaught() {
        Console.section("1.8 未捕获异常：别让线程静默死掉");

        AtomicReference<Throwable> seen = new AtomicReference<>();
        Thread bad = new Thread(() -> {
            throw new IllegalStateException("故意抛出");
        }, "ch01-boom");
        bad.setUncaughtExceptionHandler((t, e) -> {
            seen.set(e);
            Console.out("处理器收到", t.getName() + " -> " + e);
        });
        bad.start();
        Threads.join(bad);

        Console.note(
                "线程里抛出的异常不会传给 main，默认只会打印到 stderr，然后线程悄悄死掉。",
                "线程池里更危险：任务异常会被吞进 Future，或者让整个 worker 消失。",
                "所以要么统一设置 UncaughtExceptionHandler，要么在任务内部 try/catch。");

        Check.eq("异常处理器被调用", "故意抛出", seen.get() == null ? null : seen.get().getMessage());
        Check.eq("线程已死", Thread.State.TERMINATED, bad.getState());
    }

    private static void summary() {
        Console.blank();
        Console.point("start() 开新线程，run() 只是普通方法调用。");
        Console.point("六种状态里，只有 RUNNABLE 是“可运行”，不代表正在占 CPU。");
        Console.point("join = 等我结束；interrupt = 请你停下（协作式）。");
        Console.point("守护线程不阻止 JVM 退出；业务线程千万不要设成守护线程。");
        Console.point("每个线程都要有名字，否则线程转储毫无价值。");
    }
}
