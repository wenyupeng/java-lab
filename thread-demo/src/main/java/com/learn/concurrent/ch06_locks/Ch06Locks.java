package com.learn.concurrent.ch06_locks;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.StampedLock;

/**
 * 第 6 章 Lock 体系：ReentrantLock / Condition / ReadWriteLock / StampedLock。
 *
 * <p>学习目标：
 * <ol>
 *   <li>说清 synchronized 的三个局限，以及 Lock 怎么补；</li>
 *   <li>掌握 lock/unlock 模板（finally 必须解锁）；</li>
 *   <li>会用 tryLock 超时和 lockInterruptibly 处理“等不到”的情况；</li>
 *   <li>会用 Condition 实现精确唤醒，用读写锁提升读多写少的吞吐。</li>
 * </ol>
 */
public final class Ch06Locks {

    private Ch06Locks() {
    }

    public static void run() {
        Console.chapter(6, "Lock 体系 —— 可中断、可超时、可多条件");

        why();
        basic();
        tryLock();
        interruptible();
        condition();
        readWrite();
        stamped();
        compare();
    }

    private static void why() {
        Console.section("6.1 synchronized 的三个局限");

        Console.table(
                new String[]{"局限", "后果", "Lock 的补充"},
                List.of(
                        new String[]{"不能中断", "线程卡在等锁上，只能等对方释放", "lockInterruptibly()"},
                        new String[]{"不能超时", "等多久无法控制，容易拖垮线程池", "tryLock(timeout)"},
                        new String[]{"只有一个等待队列", "notify 无法指定唤醒“生产者”还是“消费者”", "多个 Condition"}
                ));

        Console.note(
                "并不是说 Lock 更好。synchronized 有 JVM 优化（偏向/轻量级锁的演变），",
                "代码更短、不会忘记解锁。原则：能用 synchronized 就用它，",
                "需要超时/中断/多条件/公平性时，才换成 Lock。");
    }

    private static void basic() {
        Console.section("6.2 ReentrantLock 基本模板");

        ReentrantLock lock = new ReentrantLock();
        int[] value = {0};
        int threads = 8;
        int iterations = 20_000;

        List<Thread> ts = Threads.startTogether("ch06-basic-", threads, id -> {
            for (int i = 0; i < iterations; i++) {
                lock.lock();
                try {
                    value[0]++;
                } finally {
                    lock.unlock();   // 必须在 finally 里，异常也要能解锁
                }
            }
        });
        Threads.joinAll(ts);

        Console.out("期望 / 实际", (threads * iterations) + " / " + value[0]);
        Console.out("isLocked", lock.isLocked());
        Console.out("holdCount（锁已被释放）", lock.getHoldCount());

        Console.note(
                "lock() 必须在 try 之前、unlock() 必须在 finally 里。",
                "如果把 lock() 写进 try，一旦 lock() 抛异常，finally 会去 unlock 一个没拿到的锁。");

        Check.eq("结果精确", (long) threads * iterations, (long) value[0]);
        Check.isFalse("结束后锁已释放", lock.isLocked());
    }

    private static void tryLock() {
        Console.section("6.3 tryLock：等不到就走人");

        ReentrantLock lock = new ReentrantLock();
        CountDownLatch held = new CountDownLatch(1);

        Thread holder = Threads.start("ch06-holder", () -> {
            lock.lock();
            try {
                held.countDown();
                Threads.sleep(400);
            } finally {
                lock.unlock();
            }
        });

        try {
            held.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long start = System.nanoTime();
        boolean got = false;
        try {
            got = lock.tryLock(100, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        long waited = (System.nanoTime() - start) / 1_000_000;

        Console.out("tryLock(100ms) 是否拿到", got);
        Console.out("实际等待", waited + " ms");

        long start2 = System.nanoTime();
        boolean got2 = false;
        try {
            got2 = lock.tryLock(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (got2) {
                lock.unlock();
            }
        }
        long waited2 = (System.nanoTime() - start2) / 1_000_000;

        Threads.join(holder);
        Console.out("tryLock(2s) 是否拿到", got2);
        Console.out("实际等待", waited2 + " ms");

        Console.note(
                "tryLock 的价值：把“无限等待”变成“有界等待”，失败就降级、重试或报错。",
                "注意 tryLock() 无参版本是“立刻返回”，不会阻塞。");

        Check.isFalse("100ms 内拿不到", got);
        Check.isTrue("等待被限制在 100ms 附近", waited < 300);
        Check.isTrue("等 2s 能拿到", got2);
    }

    private static void interruptible() {
        Console.section("6.4 lockInterruptibly：等锁时也能被叫停");

        ReentrantLock lock = new ReentrantLock();
        CountDownLatch held = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean(false);

        Thread holder = Threads.start("ch06-holder2", () -> {
            lock.lock();
            try {
                held.countDown();
                Threads.sleep(1000);
            } finally {
                lock.unlock();
            }
        });

        Thread waiter = Threads.start("ch06-waiter", () -> {
            try {
                lock.lockInterruptibly();
                try {
                    // 拿到了
                } finally {
                    lock.unlock();
                }
            } catch (InterruptedException e) {
                interrupted.set(true);
            }
        });

        try {
            held.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Threads.sleep(100);
        waiter.interrupt();

        Threads.joinAll(List.of(waiter, holder), 3000);
        Console.out("等待者被中断", interrupted.get());
        Console.out("等待者状态", waiter.getState());

        Console.note(
                "synchronized 等锁时无法被中断；lockInterruptibly 可以，",
                "这是实现“可取消任务”的关键 —— 线程池 shutdownNow 就是靠中断。");

        Check.isTrue("lockInterruptibly 被中断", interrupted.get());
        Check.eq("等待者已退出", Thread.State.TERMINATED, waiter.getState());
    }

    /** 用两个 Condition 实现的有界队列：生产者等 notFull，消费者等 notEmpty */
    private static final class BoundedQueue<T> {
        private final Object[] items;
        private int head;
        private int tail;
        private int count;
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition notFull = lock.newCondition();
        private final Condition notEmpty = lock.newCondition();

        BoundedQueue(int capacity) {
            this.items = new Object[capacity];
        }

        void put(T item) throws InterruptedException {
            lock.lock();
            try {
                while (count == items.length) {
                    notFull.await();
                }
                items[tail] = item;
                tail = (tail + 1) % items.length;
                count++;
                notEmpty.signal();       // 只唤醒一个消费者
            } finally {
                lock.unlock();
            }
        }

        @SuppressWarnings("unchecked")
        T take() throws InterruptedException {
            lock.lock();
            try {
                while (count == 0) {
                    notEmpty.await();
                }
                T item = (T) items[head];
                items[head] = null;
                head = (head + 1) % items.length;
                count--;
                notFull.signal();        // 只唤醒一个生产者
                return item;
            } finally {
                lock.unlock();
            }
        }
    }

    private static void condition() {
        Console.section("6.5 Condition：把等待队列拆成两个");

        BoundedQueue<String> queue = new BoundedQueue<>(5);
        AtomicInteger produced = new AtomicInteger();
        AtomicInteger consumed = new AtomicInteger();
        String poison = "END";

        List<Thread> consumers = Threads.startTogether("ch06-consumer-", 2, id -> {
            try {
                while (true) {
                    String item = queue.take();
                    if (poison.equals(item)) {
                        return;
                    }
                    consumed.incrementAndGet();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        List<Thread> producers = Threads.startTogether("ch06-producer-", 2, id -> {
            try {
                for (int i = 0; i < 100; i++) {
                    queue.put("P" + id + "-" + i);
                    produced.incrementAndGet();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        Threads.joinAll(producers, 10_000);
        try {
            queue.put(poison);   // 生产者全部结束后，主线程放两颗毒丸
            queue.put(poison);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Threads.joinAll(consumers, 10_000);

        Console.out("生产 / 消费", produced.get() + " / " + consumed.get());
        Console.note(
                "如果用 wait/notify 只有一个等待队列，notify 可能唤醒“同类”线程，",
                "导致生产者唤醒生产者、消费者唤醒消费者，然后全部睡死（信号丢失）。",
                "两个 Condition 让“唤醒谁”变得精确。");

        Check.eq("生产消费数量一致", produced.get(), consumed.get());
        Check.eq("一共 200 条", 200, consumed.get());
    }

    private static void readWrite() {
        Console.section("6.6 ReadWriteLock：读读并行，读写互斥");

        ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        ReentrantReadWriteLock.ReadLock readLock = rw.readLock();
        ReentrantReadWriteLock.WriteLock writeLock = rw.writeLock();

        CountDownLatch reading = new CountDownLatch(2);
        long readStart = System.nanoTime();
        List<Thread> readers = Threads.startTogether("ch06-reader-", 2, id -> {
            readLock.lock();
            try {
                reading.countDown();
                Threads.sleep(300);
            } finally {
                readLock.unlock();
            }
        });
        try {
            reading.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long writeStart = System.nanoTime();
        Thread writer = Threads.start("ch06-writer", () -> {
            writeLock.lock();
            try {
                Threads.sleep(5);
            } finally {
                writeLock.unlock();
            }
        });
        Threads.join(writer);
        long writeElapsed = (System.nanoTime() - writeStart) / 1_000_000;

        Threads.joinAll(readers);
        long readElapsed = (System.nanoTime() - readStart) / 1_000_000;

        Console.out("2 个读者各持读锁 300ms，读阶段总耗时", readElapsed + " ms");
        Console.out("写者在读锁被占期间等了", writeElapsed + " ms");

        Console.note(
                "读锁之间是共享的，所以 2 个读者并行，总耗时约 300ms 而不是 600ms；",
                "写锁是排他的，必须等所有读者退出 —— 所以写者等了将近 300ms。",
                "适合“读多写少”的缓存、配置、字典表。");

        Check.isTrue("读读并行（远小于 600ms）", readElapsed < 600);
        Check.isTrue("写者被读者挡住了一段时间", writeElapsed >= 150);
    }

    private static void stamped() {
        Console.section("6.7 StampedLock：无锁的乐观读");

        StampedLock sl = new StampedLock();
        int[] data = {1};
        AtomicInteger retries = new AtomicInteger();

        Thread writer = Threads.start("ch06-sl-writer", () -> {
            Threads.sleep(50);
            long stamp = sl.writeLock();
            try {
                data[0] = 2;
            } finally {
                sl.unlockWrite(stamp);
            }
        });

        long stamp = sl.tryOptimisticRead();
        int value = data[0];        // 乐观地读，不加锁
        Threads.sleep(200);         // 模拟读耗时，期间写者改了数据
        if (!sl.validate(stamp)) {  // 校验：这期间有没有人写过？
            retries.incrementAndGet();
            stamp = sl.readLock();  // 有写入，退化成悲观读
            try {
                value = data[0];
            } finally {
                sl.unlockRead(stamp);
            }
        }
        Threads.join(writer);

        Console.out("乐观读是否被推翻", retries.get() > 0);
        Console.out("最终读到的值", value);

        Console.note(
                "StampedLock 的读不阻塞写，写也不阻塞读的“尝试阶段”，",
                "代价是读到的数据可能不一致，必须 validate 校验、失败重读。",
                "它不可重入、不支持 Condition，用错了比 ReentrantLock 更危险 —— 谨慎使用。");

        Check.isTrue("乐观读被写操作推翻并重读", retries.get() > 0);
        Check.eq("最终读到新值", 2, value);
    }

    private static void compare() {
        Console.section("6.8 选型对照");

        Console.table(
                new String[]{"需求", "推荐", "原因"},
                List.of(
                        new String[]{"普通互斥", "synchronized", "代码短、JVM 优化好、不会忘解锁"},
                        new String[]{"需要超时/可中断", "ReentrantLock", "tryLock / lockInterruptibly"},
                        new String[]{"多个等待条件", "ReentrantLock + Condition", "精确唤醒，避免信号丢失"},
                        new String[]{"读多写少", "ReentrantReadWriteLock", "读读并行"},
                        new String[]{"读极多、写极少、能容忍重读", "StampedLock", "乐观读几乎无开销"},
                        new String[]{"简单计数", "AtomicInteger / LongAdder", "第 8 章，通常比锁快"}
                ));

        Console.out("公平锁示例", new ReentrantLock(true).isFair());
        Console.note(
                "公平锁按等待顺序分配，能避免饥饿，但吞吐更低（默认是非公平）。",
                "绝大多数场景用非公平锁即可。");

        Check.isTrue("公平锁配置生效", new ReentrantLock(true).isFair());
        Check.isFalse("默认是非公平", new ReentrantLock().isFair());
    }
}
