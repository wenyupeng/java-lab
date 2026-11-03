package com.learn.concurrent.ch16_patterns;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 第 16 章 并发设计模式与自查清单。
 *
 * <p>学习目标：
 * <ol>
 *   <li>掌握四个最常用的并发模式：不可变、线程封闭、生产者-消费者、异步编排；</li>
 *   <li>知道 Balking（balk：能不做就不做）怎么用；</li>
 *   <li>把前面 15 章的坑汇总成一张清单，上线前逐条打勾。</li>
 * </ol>
 */
public final class Ch16Patterns {

    private Ch16Patterns() {
    }

    public static void run() {
        Console.chapter(16, "并发设计模式与 20 条自查清单");

        patterns();
        balking();
        pipeline();
        pitfalls();
        checklist();
        decisionTree();
        finalWords();
    }

    private static void patterns() {
        Console.section("16.1 四个最常用的并发模式");

        Console.table(
                new String[]{"模式", "做法", "适用场景"},
                List.of(
                        new String[]{"不可变对象", "全 final 字段 + 无 setter + 不逃逸", "配置、值对象、DTO"},
                        new String[]{"线程封闭", "ThreadLocal / 局部变量", "用户上下文、SimpleDateFormat"},
                        new String[]{"生产者-消费者", "BlockingQueue", "任务分发、日志、消息"},
                        new String[]{"异步编排", "CompletableFuture / 虚拟线程", "多下游聚合、并行调用"}
                ));

        Console.note(
                "这四种模式覆盖了 90% 的并发场景。",
                "选择顺序：能不能不共享（不可变/封闭）-> 能不能用现成容器 -> 最后才自己加锁。");
    }

    /** 典型的“先检查再执行”优化：已经做过就不再重复做 */
    private static final class ExpensiveInit {
        private final AtomicBoolean initialized = new AtomicBoolean(false);
        private final AtomicInteger realInits = new AtomicInteger();

        String get() {
            if (initialized.get()) {          // 快速路径：无锁
                return "已初始化";
            }
            synchronized (this) {             // 慢路径：只走一次
                if (!initialized.get()) {
                    realInits.incrementAndGet();
                    Threads.sleep(20);        // 模拟昂贵初始化
                    initialized.set(true);
                    return "首次初始化";
                }
                return "已初始化";
            }
        }
    }

    private static void balking() {
        Console.section("16.2 Balking 模式：能不做就不做");

        ExpensiveInit init = new ExpensiveInit();
        AtomicInteger firstPath = new AtomicInteger();

        List<Thread> ts = Threads.startTogether("ch16-balk-", 20, id -> {
            if ("首次初始化".equals(init.get())) {
                firstPath.incrementAndGet();
            }
        });
        Threads.joinAll(ts);

        Console.out("20 个线程并发调用", "");
        Console.out("真正执行初始化的次数", init.realInits.get());
        Console.out("看到“首次初始化”的线程数", firstPath.get());
        Console.out("此时 initialized", init.get());

        Console.note(
                "这就是双重检查锁定（DCL）的实际用途：",
                "绝大多数调用走无锁的快速路径，只有极少数走同步块，且只真正初始化一次。",
                "注意 initialized 必须是 AtomicBoolean 或 volatile，否则快速路径会读到旧值。");

        Check.eq("只初始化一次", 1, init.realInits.get());
        Check.eq("只有一个线程走了慢路径", 1, firstPath.get());
    }

    private static void pipeline() {
        Console.section("16.3 生产者-消费者 + 异步编排");

        BlockingQueue<Integer> queue = new LinkedBlockingQueue<>(20);
        AtomicInteger processed = new AtomicInteger();
        int producers = 2;
        int perProducer = 50;

        ExecutorService consumers = Executors.newVirtualThreadPerTaskExecutor();
        for (int i = 0; i < 2; i++) {
            consumers.submit(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    Integer item = queue.poll();
                    if (item == null) {
                        if (queue.isEmpty() && producersDone) {
                            return;
                        }
                        Threads.sleep(1);
                        continue;
                    }
                    processed.incrementAndGet();
                }
            });
        }

        ExecutorService producerPool = Executors.newFixedThreadPool(producers, Threads.factory("ch16-producer"));
        try {
            List<Thread> ps = Threads.startTogether("ch16-p", producers, id -> {
                for (int i = 0; i < perProducer; i++) {
                    try {
                        queue.put(id * perProducer + i);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            });
            Threads.joinAll(ps, 5000);
            producersDone = true;

            long deadline = System.nanoTime() + 5_000_000_000L;
            while (processed.get() < producers * perProducer && System.nanoTime() < deadline) {
                Threads.sleep(5);
            }
        } catch (Exception e) {
            Console.err("流水线异常: " + e);
        } finally {
            producerPool.shutdownNow();
            consumers.shutdownNow();
        }

        Console.out("生产 / 消费", (producers * perProducer) + " / " + processed.get());
        Check.eq("全部被消费", producers * perProducer, processed.get());
    }

    private static volatile boolean producersDone = false;

    private static void pitfalls() {
        Console.section("16.4 20 个并发坑（来自前 15 章）");

        Console.table(
                new String[]{"#", "坑", "正解"},
                List.of(
                        new String[]{"1", "i++ 当原子操作", "原子类 / 锁"},
                        new String[]{"2", "volatile 当计数器", "volatile 不保证原子性"},
                        new String[]{"3", "check-then-act", "computeIfAbsent / putIfAbsent"},
                        new String[]{"4", "锁了不同对象", "锁对象要唯一且 final"},
                        new String[]{"5", "锁 String / 包装类", "用 private final Object"},
                        new String[]{"6", "同步方法里调用外部回调", "锁内不做不可控调用"},
                        new String[]{"7", "DCL 忘了 volatile", "加 volatile 或改静态内部类"},
                        new String[]{"8", "SimpleDateFormat 共享", "DateTimeFormatter"},
                        new String[]{"9", "HashMap 并发写", "ConcurrentHashMap"},
                        new String[]{"10", "synchronizedList 复合操作", "外部同步或换并发集合"},
                        new String[]{"11", "线程池用无界队列", "有界队列 + 拒绝策略"},
                        new String[]{"12", "Executors 工厂方法", "手动 new ThreadPoolExecutor"},
                        new String[]{"13", "线程池不关闭", "shutdown + awaitTermination"},
                        new String[]{"14", "任务异常被吞", "Future.get / UncaughtExceptionHandler"},
                        new String[]{"15", "死锁（锁顺序不一致）", "全局锁顺序 / tryLock 超时"},
                        new String[]{"16", "活锁（同时退让）", "随机退避"},
                        new String[]{"17", "ThreadLocal 不 remove", "finally 里 remove"},
                        new String[]{"18", "并行流里改共享变量", "reduce / collect"},
                        new String[]{"19", "并行流做 IO", "虚拟线程或自定义池"},
                        new String[]{"20", "用 currentTimeMillis 测耗时", "改用 System.nanoTime"}
                ));
    }

    private static void checklist() {
        Console.section("16.5 上线前自查（逐条打勾）");

        Console.table(
                new String[]{"检查项", "怎么做"},
                List.of(
                        new String[]{"共享状态清单", "列出所有被多线程访问的字段，逐个确认同步策略"},
                        new String[]{"锁的顺序", "写明全局锁顺序，code review 时逐处核对"},
                        new String[]{"线程都有名字", "ThreadFactory 统一命名，带业务前缀"},
                        new String[]{"线程池参数", "有界队列、明确的拒绝策略、可监控"},
                        new String[]{"关闭逻辑", "shutdown hook / try-with-resources"},
                        new String[]{"超时设置", "锁、Future、HTTP、DB 全都要有超时"},
                        new String[]{"异常处理", "任务内部 try/catch，或统一 UncaughtExceptionHandler"},
                        new String[]{"压力测试", "并发压测 + 长时间稳定性测试"},
                        new String[]{"可观测性", "线程数、队列长度、拒绝次数、BLOCKED 数"},
                        new String[]{"降级预案", "线程池满时返回什么？限流还是排队？"}
                ));
    }

    private static void decisionTree() {
        Console.section("16.6 决策树：这段代码要不要加锁？");

        Console.note(
                "① 这份状态会被多个线程访问吗？",
                "     └─ 不会 -> 不用管（局部变量、单线程对象）",
                "② 能改成不可变吗？",
                "     └─ 能 -> 加 final，别加锁",
                "③ 能改成线程私有吗（ThreadLocal / 每线程一份）？",
                "     └─ 能 -> 封闭它",
                "④ 能用现成的并发容器 / 原子类吗？",
                "     └─ 能 -> 用它们（ConcurrentHashMap / AtomicXxx / BlockingQueue）",
                "⑤ 临界区里有多个变量要保持一致吗？",
                "     └─ 是 -> synchronized 或 ReentrantLock",
                "⑥ 需要超时 / 可中断 / 多条件吗？",
                "     └─ 是 -> ReentrantLock + Condition",
                "⑦ 读远多于写吗？",
                "     └─ 是 -> ReadWriteLock / CopyOnWrite / StampedLock");

        Console.point("顺序很重要：先想“不共享”，再想“用现成的”，最后才自己加锁。");
    }

    private static void finalWords() {
        Console.blank();
        Console.point("并发编程的核心不是 API，而是“谁在什么时候能看到什么”。");
        Console.point("写之前问三句：谁共享？谁修改？谁保证顺序？");
        Console.point("拿不准就加锁，锁对了再谈性能；先正确，再快。");
    }
}
