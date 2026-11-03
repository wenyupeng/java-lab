package com.learn.concurrent.ch14_forkjoin;

import com.learn.concurrent.support.Check;
import com.learn.concurrent.support.Console;
import com.learn.concurrent.support.Threads;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/**
 * 第 14 章 ForkJoin 与并行流：把任务拆开，让多个核一起干。
 *
 * <p>学习目标：
 * <ol>
 *   <li>理解分治 + 工作窃取；</li>
 *   <li>会写 RecursiveTask；</li>
 *   <li>知道并行流的正确用法与四个陷阱；</li>
 *   <li>能判断“这件事到底该不该并行”。</li>
 * </ol>
 */
public final class Ch14ForkJoin {

    private Ch14ForkJoin() {
    }

    public static void run() {
        Console.chapter(14, "ForkJoin 与并行流 —— 分治、工作窃取与它的陷阱");

        concept();
        recursiveTask();
        parallelStream();
        pitfalls();
        whenToUse();
        summary();
    }

    private static void concept() {
        Console.section("14.1 分治与工作窃取");

        Console.note(
                "ForkJoinPool 的思路：把大任务递归拆成小任务（fork），再合并结果（join）。",
                "每个 worker 线程有自己的双端队列：",
                "  - 自己 fork 出的任务压到队头，自己取（LIFO，缓存友好）；",
                "  - 空闲线程去别的队列【尾部】偷任务（FIFO，减少竞争）。",
                "这就是 work-stealing：忙的忙死，闲的就去帮忙。");

        Console.out("本机核心数", Runtime.getRuntime().availableProcessors());
        Console.out("commonPool 并行度", ForkJoinPool.commonPool().getParallelism());
        Console.note("并行度默认是 核心数 - 1（留一个给主线程）。");
    }

    /** 分治求和 */
    private static final class SumTask extends RecursiveTask<Long> {
        private static final int THRESHOLD = 10_000;

        private final long[] data;
        private final int lo;
        private final int hi;

        SumTask(long[] data, int lo, int hi) {
            this.data = data;
            this.lo = lo;
            this.hi = hi;
        }

        @Override
        protected Long compute() {
            if (hi - lo <= THRESHOLD) {
                long sum = 0;
                for (int i = lo; i < hi; i++) {
                    sum += data[i];
                }
                return sum;
            }
            int mid = (lo + hi) >>> 1;
            SumTask left = new SumTask(data, lo, mid);
            SumTask right = new SumTask(data, mid, hi);
            left.fork();              // 左半部分交给别的线程（或自己稍后处理）
            long rightResult = right.compute();   // 右半部分自己算
            long leftResult = left.join();        // 等左边
            return leftResult + rightResult;
        }
    }

    private static void recursiveTask() {
        Console.section("14.2 RecursiveTask：并行求和");

        long[] data = new long[1_000_000];
        long expected = 0;
        for (int i = 0; i < data.length; i++) {
            data[i] = i + 1;
            expected += data[i];
        }

        long parStart = System.nanoTime();
        long parallel = ForkJoinPool.commonPool().invoke(new SumTask(data, 0, data.length));
        long parMs = (System.nanoTime() - parStart) / 1_000_000;

        long seqStart = System.nanoTime();
        long sequential = 0;
        for (long v : data) {
            sequential += v;
        }
        long seqMs = (System.nanoTime() - seqStart) / 1_000_000;

        Console.out("期望值", expected);
        Console.out("并行结果", parallel);
        Console.out("串行结果", sequential);
        Console.out("并行耗时 / 串行耗时", parMs + " ms / " + seqMs + " ms");

        Console.note(
                "这个例子里并行不一定更快：内存带宽、拆分开销都会吃掉收益。",
                "ForkJoin 的收益来自“计算量大 + 可拆分 + 无共享状态”，三者缺一不可。");

        Check.eq("并行结果正确", expected, parallel);
        Check.eq("串行结果正确", expected, sequential);
    }

    private static void parallelStream() {
        Console.section("14.3 parallelStream：底层就是 commonPool");

        long expected = 500_000_500_000L;

        long sum = LongStream.rangeClosed(1, 1_000_000).parallel().sum();
        Console.out("LongStream.parallel().sum()", sum);
        Check.eq("并行流求和", expected, sum);

        List<Integer> ordered = IntStream.range(0, 10).parallel()
                .boxed()
                .collect(Collectors.toList());
        Console.out("并行流 collect", ordered);
        Check.eq("collect 保持顺序", 10, ordered.size());
        Check.eq("第一个元素是 0", 0, ordered.get(0));

        Console.note(
                "parallel() 使用的是 ForkJoinPool.commonPool()，全 JVM 共享。",
                "如果有阻塞操作（IO、锁等待），会把这个公共池占满，影响所有并行流。");

        Console.blank();
        Console.point("小数据量时，并行反而更慢（拆分+合并的开销超过收益）");
        List<Integer> small = new ArrayList<>();
        for (int i = 0; i < 1_000; i++) {
            small.add(i);
        }
        long seqMs = timeOf(() -> small.stream().mapToLong(Integer::longValue).sum());
        long parMs = timeOf(() -> small.parallelStream().mapToLong(Integer::longValue).sum());
        Console.out("1000 个元素：串行 / 并行", seqMs + " ms / " + parMs + " ms");
    }

    private static void pitfalls() {
        Console.section("14.4 并行流的四个陷阱");

        Console.point("陷阱 1：在并行流里修改共享可变状态");
        long[] total = {0};
        long expected = 100_000L * 100_001L / 2;
        long observed = expected;       // 先等于期望值，保证循环会进入
        int rounds = 0;
        while (rounds < 5 && observed == expected) {
            rounds++;
            total[0] = 0;
            LongStream.rangeClosed(1, 100_000).parallel().forEach(i -> total[0] += i);
            observed = total[0];
        }
        Console.out("期望 / 实际", expected + " / " + observed);
        Console.out("轮次", rounds);
        Console.warn("long[] 是共享可变状态，+= 不是原子操作 —— 并行流不会帮你加锁。");
        Console.point("正解：用 reduce / collect / LongAdder，不要用 forEach 改外部变量");

        Check.isTrue("确实算错了", observed != expected);

        Console.blank();
        Console.point("陷阱 2：拆得不对，结果就丢（用 reduce 才是对的）");
        long correct = LongStream.rangeClosed(1, 100_000).parallel().reduce(0, Long::sum);
        Console.out("reduce 结果", correct);
        Check.eq("reduce 正确", expected, correct);

        Console.blank();
        Console.point("陷阱 3：以为 forEach 会保持顺序");
        List<Integer> unordered = Collections.synchronizedList(new ArrayList<>());
        IntStream.range(0, 20).parallel().forEach(unordered::add);
        List<Integer> viaOrdered = IntStream.range(0, 20).parallel().boxed().collect(Collectors.toList());
        Console.out("forEach 的结果（顺序通常乱）", unordered);
        Console.out("forEachOrdered / collect", viaOrdered);
        Check.eq("collect 保证顺序", "[0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19]",
                viaOrdered.toString());

        Console.blank();
        Console.point("陷阱 4：在并行流里做阻塞 IO");
        Console.note(
                "commonPool 只有几个线程，一个阻塞任务就能让整个 JVM 的并行流卡住。",
                "IO 密集请用 CompletableFuture + 自定义线程池，或者虚拟线程。");
    }

    private static void whenToUse() {
        Console.section("14.5 该不该并行：三个问题");

        Console.table(
                new String[]{"问题", "如果是", "如果否"},
                List.of(
                        new String[]{"数据量够大吗（通常 > 1 万）", "可以并行", "串行更快"},
                        new String[]{"任务可拆分且无共享状态吗", "可以并行", "别并行"},
                        new String[]{"里面有阻塞 IO 吗", "别用并行流", "可以并行"}
                ));

        Console.note(
                "并行流适合：纯 CPU 计算、大数组/大集合、无状态、结果可合并。",
                "不适合：IO、状态共享、需要顺序、数据量小、嵌套在别的并行流里。");
    }

    private static void summary() {
        Console.blank();
        Console.point("ForkJoin = 分治 + 工作窃取；RecursiveTask 是标准写法。");
        Console.point("parallelStream 底层就是 commonPool，全 JVM 共享，别放阻塞任务。");
        Console.point("并行流里禁止修改共享可变状态，用 reduce/collect。");
        Console.point("数据量小的时候，并行一定更慢。");
        Console.point("IO 密集请优先考虑虚拟线程（第 13 章）。");
    }

    private static long timeOf(Runnable action) {
        long start = System.nanoTime();
        action.run();
        return (System.nanoTime() - start) / 1_000_000;
    }
}
