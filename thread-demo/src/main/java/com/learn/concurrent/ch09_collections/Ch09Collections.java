package com.learn.concurrent.ch09_collections;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 第 9 章 并发容器：不要自己给集合加锁。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道普通集合并发修改会发生什么（丢失、损坏、CME）；</li>
 *   <li>会用 ConcurrentHashMap 的原子复合操作；</li>
 *   <li>知道 CopyOnWriteArrayList 适合什么场景；</li>
 *   <li>会用 BlockingQueue 写生产者-消费者，而不必手写 wait/notify。</li>
 * </ol>
 */
public final class Ch09Collections {

    private Ch09Collections() {
    }

    public static void run() {
        Console.chapter(9, "并发容器 —— ConcurrentHashMap / COW / BlockingQueue");

        overview();
        hashMapRace();
        concurrentHashMap();
        computeOnce();
        copyOnWrite();
        blockingQueue();
        synchronizedList();
        summary();
    }

    private static void overview() {
        Console.section("9.1 fail-fast 与 fail-safe");

        Console.table(
                new String[]{"集合", "并发修改时", "机制"},
                List.of(
                        new String[]{"ArrayList / HashMap", "抛 ConcurrentModificationException", "fail-fast：modCount 校验"},
                        new String[]{"ConcurrentHashMap", "不抛，弱一致迭代", "fail-safe：分段/CAS + 无锁读"},
                        new String[]{"CopyOnWriteArrayList", "不抛，迭代的是快照", "写时复制"},
                        new String[]{"Collections.synchronizedXxx", "迭代时仍可能抛", "只给单方法加锁，复合操作不原子"}
                ));

        Console.note(
                "fail-fast 只是“尽力检测”，不是线程安全保证；",
                "真正并发场景请直接选并发容器，不要给普通集合套 synchronized。");
    }

    private static void hashMapRace() {
        Console.section("9.2 普通 HashMap 并发 put 会怎样");

        int threads = 8;
        int perThread = 5_000;
        int expected = threads * perThread;

        int observed = expected;
        int rounds = 0;
        boolean corrupt = false;

        while (rounds < 5 && observed >= expected && !corrupt) {
            rounds++;
            Map<Integer, Integer> map = new HashMap<>();
            try {
                List<Thread> ts = Threads.startTogether("ch09-hashmap-", threads, id -> {
                    for (int i = 0; i < perThread; i++) {
                        map.put(id * perThread + i, i);
                    }
                });
                Threads.joinAll(ts);
                observed = map.size();
            } catch (Throwable t) {
                corrupt = true;
                Console.out("直接抛异常", t.getClass().getSimpleName());
            }
        }

        Console.out("期望大小", expected);
        Console.out("实测大小", observed);
        Console.out("轮次", rounds);
        Console.note(
                "HashMap 没有并发保护：rehash 时多个线程同时搬数据，会丢节点，甚至链表成环。",
                "JDK 7 的成环会导致 CPU 100% 死循环；JDK 8 改成尾插法后不再成环，但仍会丢数据。");

        Check.isTrue("确实丢了数据或直接异常", observed < expected || corrupt);
    }

    private static void concurrentHashMap() {
        Console.section("9.3 ConcurrentHashMap：同样的压力，一个不少");

        int threads = 8;
        int perThread = 5_000;
        int expected = threads * perThread;

        Map<Integer, Integer> map = new ConcurrentHashMap<>();
        List<Thread> ts = Threads.startTogether("ch09-chm-", threads, id -> {
            for (int i = 0; i < perThread; i++) {
                map.put(id * perThread + i, i);
            }
        });
        Threads.joinAll(ts);

        Console.out("期望 / 实测", expected + " / " + map.size());
        Console.note(
                "读操作几乎无锁（volatile 读），写操作只锁桶头节点 —— 分段思想。",
                "size() 在并发下只是“估计值”，不要拿它做精确判断。");

        Check.eq("一个不少", expected, map.size());
    }

    private static void computeOnce() {
        Console.section("9.4 computeIfAbsent：复合操作的原子版本");

        ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();
        AtomicInteger computed = new AtomicInteger();

        List<Thread> ts = Threads.startTogether("ch09-compute-", 16, id -> {
            String value = cache.computeIfAbsent("key", k -> {
                computed.incrementAndGet();
                Threads.sleep(20);           // 模拟昂贵的初始化
                return "expensive-value";
            });
            if (!"expensive-value".equals(value)) {
                Console.err("拿到不一致的值: " + value);
            }
        });
        Threads.joinAll(ts);

        Console.out("16 个线程并发请求同一个 key", "");
        Console.out("实际计算次数", computed.get());
        Console.out("缓存大小", cache.size());

        Console.note(
                "对比第 2 章的 check-then-act：那里两个线程都插入了；",
                "这里 ConcurrentHashMap 保证同一个 key 的映射函数只执行一次。",
                "注意：映射函数里不要做长时间阻塞或递归修改同一个 map（会死锁）。");

        Check.eq("只计算一次", 1, computed.get());
        Check.eq("缓存一个条目", 1, cache.size());
    }

    private static void copyOnWrite() {
        Console.section("9.5 CopyOnWriteArrayList：读多写少的场景");

        CopyOnWriteArrayList<String> list = new CopyOnWriteArrayList<>();
        AtomicInteger readErrors = new AtomicInteger();
        AtomicInteger reads = new AtomicInteger();

        List<Thread> readers = Threads.startTogether("ch09-cow-reader-", 3, id -> {
            for (int round = 0; round < 200; round++) {
                try {
                    for (String s : list) {
                        reads.incrementAndGet();
                        if (s == null) {
                            readErrors.incrementAndGet();
                        }
                    }
                } catch (Throwable t) {
                    readErrors.incrementAndGet();
                }
                Threads.sleep(1);
            }
        });

        Thread writerDone = Threads.start("ch09-cow-writer", () -> {
            for (int i = 0; i < 500; i++) {
                list.add("item-" + i);
                Threads.sleep(1);
            }
        });

        Threads.joinAll(readers);
        Threads.join(writerDone);

        Console.out("写入条目数", list.size());
        Console.out("读取次数", reads.get());
        Console.out("读取异常/空值", readErrors.get());

        Console.note(
                "写操作会复制整个数组，所以写很贵；读完全无锁，且迭代器看到的是“写入那一刻的快照”。",
                "适合：监听器列表、白名单、配置项 —— 读远多于写，且元素不多。",
                "绝对不能用于“写多”或“元素很多”的场景。");

        Check.eq("最终大小", 500, list.size());
        Check.eq("读取过程中没有异常", 0, readErrors.get());
    }

    private static void blockingQueue() {
        Console.section("9.6 BlockingQueue：生产者-消费者的标准答案");

        BlockingQueue<String> queue = new ArrayBlockingQueue<>(10);
        String poison = "END";
        AtomicInteger produced = new AtomicInteger();
        AtomicInteger consumed = new AtomicInteger();

        List<Thread> consumers = Threads.startTogether("ch09-consumer-", 2, id -> {
            try {
                while (true) {
                    String item = queue.take();      // 空队列时自动阻塞
                    if (poison.equals(item)) {
                        return;
                    }
                    consumed.incrementAndGet();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        List<Thread> producers = Threads.startTogether("ch09-producer-", 2, id -> {
            try {
                for (int i = 0; i < 250; i++) {
                    queue.put("P" + id + "-" + i);   // 满队列时自动阻塞
                    produced.incrementAndGet();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        Threads.joinAll(producers, 10_000);
        try {
            queue.put(poison);
            queue.put(poison);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Threads.joinAll(consumers, 10_000);

        Console.out("生产 / 消费", produced.get() + " / " + consumed.get());
        Console.out("队列剩余", queue.size());

        Console.note(
                "BlockingQueue 内部已经处理好了锁、等待、唤醒，不需要你写 wait/notify。",
                "这就是“不要自己造轮子”的典型：手写的 wait/notify 版本极容易丢信号或死锁。");

        Check.eq("生产消费相等", produced.get(), consumed.get());
        Check.eq("一共 500 条", 500, consumed.get());
    }

    private static void synchronizedList() {
        Console.section("9.7 Collections.synchronizedList 也不是万能的");

        List<Integer> list = Collections.synchronizedList(new ArrayList<>());
        int threads = 8;
        int value = 7;

        int duplicates = 0;
        int rounds = 0;
        while (rounds < 5 && duplicates == 0) {
            rounds++;
            list.clear();
            List<Thread> ts = Threads.startTogether("ch09-synclist-", threads, id -> {
                if (!list.contains(value)) {    // 两个方法各自加锁，但组合起来不原子
                    Threads.sleep(1);           // 故意把窗口放大，方便观察
                    list.add(value);
                }
            });
            Threads.joinAll(ts);
            duplicates = list.size() - 1;
        }

        Console.out("8 个线程都想插入同一个值", "");
        Console.out("最终元素个数", list.size());
        Console.out("重复插入次数", Math.max(duplicates, 0));
        Console.out("轮次", rounds);

        Console.note(
                "synchronizedList 只保证“单个方法”原子，contains + add 这个组合仍然有竞态。",
                "要组合原子性，必须自己 synchronized (list) 把两步包起来，",
                "或者直接用 ConcurrentHashMap.newKeySet() / CopyOnWriteArraySet 这类并发集合。");

        Check.isTrue("出现了重复插入", list.size() > 1);
    }

    private static void summary() {
        Console.blank();
        Console.point("普通集合不能跨线程共享写；并发场景直接用并发容器。");
        Console.point("ConcurrentHashMap 的 computeIfAbsent / putIfAbsent 是原子复合操作。");
        Console.point("CopyOnWriteArrayList 读多写少；BlockingQueue 是生产者消费者的标准件。");
        Console.point("synchronizedXxx 只锁单方法，复合操作仍需外部同步。");
        Console.point("并发容器的 size() 通常是估计值，别用它做业务判断。");
    }
}
