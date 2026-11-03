package com.learn.concurrent.ch12_future;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 第 12 章 Future 与 CompletableFuture：把异步任务编排起来。
 *
 * <p>学习目标：
 * <ol>
 *   <li>会用 Callable + Future 提交任务、取结果、设超时、取消；</li>
 *   <li>知道 Future 的局限，以及 CompletableFuture 怎么补；</li>
 *   <li>掌握 thenApply / thenCompose / thenCombine / allOf / anyOf；</li>
 *   <li>知道异常和超时怎么处理。</li>
 * </ol>
 */
public final class Ch12Future {

    private Ch12Future() {
    }

    public static void run() {
        Console.chapter(12, "Future 与 CompletableFuture —— 异步编排");

        future();
        futureLimits();
        create();
        chains();
        combine();
        exceptional();
        timeout();
        summary();
    }

    private static void future() {
        Console.section("12.1 Callable + Future：最基础的异步");

        ExecutorService pool = Executors.newFixedThreadPool(3, Threads.factory("ch12-future"));
        try {
            Future<Integer> future = pool.submit(() -> {
                Threads.sleep(100);
                return 42;
            });

            Console.out("刚提交时 isDone", future.isDone());
            int value = future.get();                 // 阻塞直到完成
            Console.out("get() 的结果", value);
            Console.out("完成后 isDone", future.isDone());

            Future<Integer> slow = pool.submit(() -> {
                Threads.sleep(2000);
                return 1;
            });
            try {
                slow.get(100, TimeUnit.MILLISECONDS);
                Console.err("不应该走到这里");
            } catch (TimeoutException e) {
                Console.out("超时控制", "100ms 内没完成，抛 TimeoutException");
            }
            slow.cancel(true);

            Check.eq("Future 拿到结果", 42, value);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            Console.err("任务异常: " + e.getCause());
        } finally {
            pool.shutdownNow();
        }
    }

    private static void futureLimits() {
        Console.section("12.2 Future 的三个局限");

        Console.table(
                new String[]{"局限", "后果", "CompletableFuture 的解法"},
                List.of(
                        new String[]{"不能组合", "两个异步结果没法直接相加", "thenCombine / allOf"},
                        new String[]{"不能链式", "拿到结果后还要再写回调", "thenApply / thenCompose"},
                        new String[]{"get() 阻塞且无回调", "只能轮询或阻塞等待", "whenComplete / handle"}
                ));

        Console.note("Future 是“提货单”，CompletableFuture 是“流水线”。");

        ExecutorService pool = Executors.newSingleThreadExecutor(Threads.factory("ch12-cancel"));
        Future<String> f = pool.submit(() -> {
            Threads.sleep(5000);
            return "never";
        });
        f.cancel(true);
        Check.thrown("取消后再 get 抛 CancellationException", CancellationException.class, f::get);
        pool.shutdownNow();
    }

    private static void create() {
        Console.section("12.3 创建 CompletableFuture");

        CompletableFuture<String> done = CompletableFuture.completedFuture("已完成");
        Console.out("completedFuture", done.join());

        ExecutorService pool = Executors.newFixedThreadPool(2, Threads.factory("ch12-create"));
        try {
            CompletableFuture<String> async = CompletableFuture.supplyAsync(() -> {
                Threads.sleep(50);
                return "supplyAsync 的结果";
            }, pool);
            Console.out("supplyAsync.join()", async.join());

            CompletableFuture<Void> run = CompletableFuture.runAsync(() -> Threads.sleep(10), pool);
            Console.out("runAsync.join()", run.join() == null ? "null（无返回值）" : run.join());

            Check.eq("completedFuture", "已完成", done.join());
            Check.eq("supplyAsync", "supplyAsync 的结果", async.join());
        } finally {
            pool.shutdown();
        }
    }

    private static void chains() {
        Console.section("12.4 链式：thenApply / thenCompose / thenCombine");

        ExecutorService pool = Executors.newFixedThreadPool(3, Threads.factory("ch12-chain"));
        try {
            String result = CompletableFuture
                    .supplyAsync(() -> "hello", pool)
                    .thenApply(String::toUpperCase)          // 同步转换，返回普通值
                    .thenApply(s -> s + "-" + 42)
                    .join();
            Console.out("thenApply 链", result);

            CompletableFuture<String> nested = CompletableFuture
                    .supplyAsync(() -> "user-1", pool)
                    .thenCompose(id -> CompletableFuture.supplyAsync(() -> "订单 of " + id, pool));  // 返回另一个 Future
            Console.out("thenCompose", nested.join());

            CompletableFuture<String> combined = CompletableFuture
                    .supplyAsync(() -> "价格 100", pool)
                    .thenCombine(CompletableFuture.supplyAsync(() -> "折扣 20", pool),
                            (price, discount) -> price + " + " + discount);
            Console.out("thenCombine", combined.join());

            Console.note(
                    "thenApply：Function<T,R>，把结果映射成另一个值。",
                    "thenCompose：Function<T, CompletionStage<U>>，把“嵌套的 Future”拍平（类似 flatMap）。",
                    "thenCombine：等两个都完成后合并 —— 这是 Future 做不到的事。");

            Check.eq("thenApply 链结果", "HELLO-42", result);
            Check.eq("thenCompose 结果", "订单 of user-1", nested.join());
        } finally {
            pool.shutdown();
        }
    }

    private static void combine() {
        Console.section("12.5 并行编排：allOf / anyOf");

        ExecutorService pool = Executors.newFixedThreadPool(3, Threads.factory("ch12-parallel"));
        try {
            long start = System.nanoTime();
            CompletableFuture<String> a = slowTask("A", 300, pool);
            CompletableFuture<String> b = slowTask("B", 300, pool);
            CompletableFuture<String> c = slowTask("C", 300, pool);

            CompletableFuture.allOf(a, b, c).join();
            long elapsed = (System.nanoTime() - start) / 1_000_000;

            Console.out("三个 300ms 的任务，allOf 耗时", elapsed + " ms");
            Console.out("结果", a.join() + b.join() + c.join());
            Console.note("串行要 900ms，并行只要约 300ms —— 这就是异步编排的价值。");

            long anyStart = System.nanoTime();
            CompletableFuture<String> fast = slowTask("快", 50, pool);
            CompletableFuture<String> slow = slowTask("慢", 800, pool);
            String winner = CompletableFuture.anyOf(fast, slow).thenApply(Object::toString).join();
            long anyElapsed = (System.nanoTime() - anyStart) / 1_000_000;
            Console.out("anyOf 返回", winner + "（耗时 " + anyElapsed + " ms）");

            Check.isTrue("并行远快于串行 900ms", elapsed < 700);
            Check.eq("anyOf 取最快的结果", "快", winner);
        } finally {
            pool.shutdown();
        }
    }

    private static CompletableFuture<String> slowTask(String name, long millis, ExecutorService pool) {
        return CompletableFuture.supplyAsync(() -> {
            Threads.sleep(millis);
            return name;
        }, pool);
    }

    private static void exceptional() {
        Console.section("12.6 异常处理：exceptionally / handle / whenComplete");

        ExecutorService pool = Executors.newFixedThreadPool(2, Threads.factory("ch12-ex"));
        AtomicReference<String> hook = new AtomicReference<>();

        try {
            String fallback = CompletableFuture.<String>supplyAsync(() -> {
                        throw new IllegalStateException("下游服务挂了");
                    }, pool)
                    .exceptionally(e -> "兜底值（原因：" + e.getCause().getMessage() + "）")
                    .join();
            Console.out("exceptionally", fallback);

            String handled = CompletableFuture.<String>supplyAsync(() -> {
                        throw new IllegalArgumentException("参数错误");
                    }, pool)
                    .handle((v, e) -> e == null ? v : "handle 转成了成功：" + e.getCause().getMessage())
                    .join();
            Console.out("handle", handled);

            String normal = CompletableFuture.supplyAsync(() -> "正常结果", pool)
                    .whenComplete((v, e) -> hook.set("whenComplete 看到了 " + v + " / 异常=" + e))
                    .join();
            Console.out("whenComplete", hook.get());

            Console.note(
                    "exceptionally：只处理异常，返回兜底值。",
                    "handle：无论成功失败都会执行，可以同时处理两种结果。",
                    "whenComplete：观察者，不改变结果（适合打日志、埋点）。",
                    "注意 join() 抛的是 CompletionException，cause 才是真正的异常；get() 抛 ExecutionException。");

            Check.isTrue("exceptionally 返回兜底", fallback.startsWith("兜底值"));
            Check.isTrue("handle 转成成功", handled.startsWith("handle 转成了成功"));
            Check.eq("正常结果不受影响", "正常结果", normal);
        } finally {
            pool.shutdown();
        }
    }

    private static void timeout() {
        Console.section("12.7 超时：orTimeout / completeOnTimeout");

        ExecutorService pool = Executors.newSingleThreadExecutor(Threads.factory("ch12-timeout"));
        try {
            CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> {
                Threads.sleep(2000);
                return "太慢了";
            }, pool);

            Check.thrown("orTimeout 抛 CompletionException", CompletionException.class,
                    () -> slow.orTimeout(100, TimeUnit.MILLISECONDS).join());
            Console.out("orTimeout", "100ms 后以 TimeoutException 结束");

            CompletableFuture<String> withDefault = CompletableFuture
                    .supplyAsync(() -> {
                        Threads.sleep(2000);
                        return "太慢了";
                    }, pool)
                    .completeOnTimeout("默认值", 100, TimeUnit.MILLISECONDS);
            Console.out("completeOnTimeout", withDefault.join());

            Console.note(
                    "orTimeout：超时就异常结束；completeOnTimeout：超时就给个默认值。",
                    "它们不会真的“取消”底层任务 —— 任务还在跑，只是结果不要了。要真正取消得自己管 Future。");

            Check.eq("超时给了默认值", "默认值", withDefault.join());
        } finally {
            pool.shutdownNow();
        }
    }

    private static void summary() {
        Console.blank();
        Console.point("Callable + Future 只能“提交-等待”，不能编排。");
        Console.point("thenApply 映射、thenCompose 拍平、thenCombine 合并、allOf/anyOf 编排。");
        Console.point("异常用 exceptionally/handle；超时用 orTimeout/completeOnTimeout。");
        Console.point("阻塞型任务一定要传自己的线程池，别用 ForkJoinPool.commonPool（第 14 章）。");
        Console.point("异步不是银弹：先问“真的需要并行吗”，再问“线程池够不够”。");
    }
}
