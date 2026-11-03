package com.learn.datetime.ch05_instant;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.UnsupportedTemporalTypeException;

/**
 * 第 5 章 Instant / Clock：时间轴上绝对的一点。
 *
 * <p>学习目标：
 * <ol>
 *   <li>建立“时间轴（timeline）”概念：Instant 是唯一不需要时区的时间类型；</li>
 *   <li>会做 epoch 秒/毫秒/纳秒之间的换算；</li>
 *   <li>知道 Instant 只支持“固定长度”的单位，问它“一个月”会抛异常；</li>
 *   <li>会用 Clock 把“现在”变成可注入的依赖，从而写出可测试的代码。</li>
 * </ol>
 */
public final class Ch05Instant {

    private Ch05Instant() {
    }

    public static void run() {
        Console.chapter(5, "Instant / Clock —— 时间轴上绝对的一点");

        concept();
        create();
        fields();
        arithmetic();
        limitsOfInstant();
        precision();
        clock();
        elapsed();
        summary();
    }

    private static void concept() {
        Console.section("5.1 三种“时间”，先分清再学 API");

        Console.note(
                "1) Instant            时间轴上的一个点，单位是“从 1970-01-01T00:00:00Z 起过了多久”，",
                "                      它没有时区、没有年月日，是机器的语言。",
                "2) LocalDateTime      墙上挂钟显示的时间，“2024-03-31 12:00”，但没说这是哪个时区的钟。",
                "3) ZonedDateTime      “某个时区的挂钟时间”，2024-03-31 12:00+08:00[Asia/Shanghai]。",
                "",
                "三者可以互相换算，但换算必须有一样东西搭桥：时区（或偏移）。");

        Console.point("存储、传输、比较先后 -> Instant；展示、业务规则 -> LocalDate/Time/Zoned。");
        Console.point("Date 其实就是“包装了 Instant 的一个 long”。");
    }

    private static void create() {
        Console.section("5.2 创建：epoch 秒 / 毫秒 / 纳秒");

        Console.out("Instant.now()", Instant.now());
        Console.out("Instant.EPOCH", Instant.EPOCH);
        Console.out("ofEpochSecond(0)", Instant.ofEpochSecond(0));
        Console.out("ofEpochSecond(1_000_000)", Instant.ofEpochSecond(1_000_000));
        Console.out("ofEpochSecond(1_000_000, 500_000_000)", Instant.ofEpochSecond(1_000_000, 500_000_000));
        Console.out("ofEpochMilli(1711886400000)", Instant.ofEpochMilli(1711886400000L));
        Console.out("parse(带 9 位小数)", Instant.parse("2024-03-31T12:00:00.123456789Z"));

        Console.note(
                "ofEpochSecond(秒, 纳秒调整) 里的纳秒可以是任意 long，会被归一化：",
                "ofEpochSecond(0, 1_500_000_000) 等价于 1.5 秒。");
        Console.out("ofEpochSecond(0, 1_500_000_000)", Instant.ofEpochSecond(0, 1_500_000_000));

        Check.eq("归一化后是 1.5 秒", 1L, Instant.ofEpochSecond(0, 1_500_000_000).getEpochSecond());
        Check.eq("纳秒部分 500ms", 500_000_000, Instant.ofEpochSecond(0, 1_500_000_000).getNano());
    }

    private static void fields() {
        Console.section("5.3 拆解：只有两个数字");

        Instant i = Instant.parse("2024-03-31T12:00:00.123456789Z");
        Console.out("instant", i);
        Console.out("getEpochSecond()", i.getEpochSecond());
        Console.out("getNano()", i.getNano());
        Console.out("toEpochMilli()", i.toEpochMilli());

        Console.note(
                "Instant 内部 = epochSecond（秒）+ nano（0~999,999,999 纳秒）。",
                "所以它能精确到纳秒，而 Date 只有毫秒。");
        Check.eq("秒部分", 1711886400L, i.getEpochSecond());
        Check.eq("纳秒部分", 123_456_789, i.getNano());
        Check.eq("毫秒丢掉纳秒", 1711886400123L, i.toEpochMilli());
    }

    private static void arithmetic() {
        Console.section("5.4 运算：加减的永远是“物理时长”");

        Instant i = Instant.parse("2024-03-31T12:00:00Z");
        Console.out("plusSeconds(3600)", i.plusSeconds(3600));
        Console.out("plus(Duration.ofHours(1))", i.plus(Duration.ofHours(1)));
        Console.out("minusMillis(1)", i.minusMillis(1));
        Console.out("truncatedTo(DAYS)", i.plusSeconds(3661).truncatedTo(ChronoUnit.DAYS));
        Console.out("truncatedTo(HOURS)", i.plusSeconds(3661).truncatedTo(ChronoUnit.HOURS));

        Console.note(
                "plus 1 天 = plus 86400 秒，永远等于 24 小时。",
                "这一点和 ZonedDateTime 完全不同（夏令时那天可能只有 23 小时），第 7 章会重点讲。");

        Check.eq("1 小时 = 3600 秒", 3600L, ChronoUnit.SECONDS.between(i, i.plusSeconds(3600)));
        Check.eq("truncate 到天", Instant.parse("2024-03-31T00:00:00Z"),
                i.plusSeconds(3661).truncatedTo(ChronoUnit.DAYS));
    }

    private static void limitsOfInstant() {
        Console.section("5.5 Instant 的边界：它不认识“月”和“年”");

        Instant i = Instant.parse("2024-03-31T12:00:00Z");
        Console.out("Instant.MIN", Instant.MIN);
        Console.out("Instant.MAX", Instant.MAX);
        Console.out("范围", "约 ±10 亿年");

        Console.note(
                "Instant 只支持“固定长度”的单位：纳秒/微秒/毫秒/秒/分/时/半天/天。",
                "因为一个月、一年有多少天并不固定，所以下面这一行必然失败：");

        Check.thrown("plus(1, MONTHS) 不支持", UnsupportedTemporalTypeException.class,
                () -> i.plus(1, ChronoUnit.MONTHS));
        Check.isFalse("isSupported(MONTHS)", i.isSupported(ChronoUnit.MONTHS));
        Check.isTrue("isSupported(DAYS)", i.isSupported(ChronoUnit.DAYS));

        Console.point("想算“三个月后”，必须先落到某个日历（LocalDate/ZonedDateTime）上。");
    }

    private static void precision() {
        Console.section("5.6 精度：API 支持纳秒，系统时钟通常只到微秒/毫秒");

        Clock clock = Clock.systemUTC();
        Instant a = clock.instant();
        Instant b = clock.instant();

        Console.out("两次调用之间的间隔", Duration.between(a, b));
        Console.out("差值纳秒", Duration.between(a, b).toNanos());
        Console.out("系统时钟的精度取决于操作系统", System.getProperty("os.name"));

        Console.note(
                "在 Windows 上通常能拿到 100 纳秒~1 微秒级别；Linux 上通常也是微秒级。",
                "所以“纳秒精度”是说类型能表示，不是说系统时钟真能分辨。",
                "需要严格单调、高精度计时，用 System.nanoTime()（5.8 节）。");

        Console.out("Clock.systemUTC().millis()", clock.millis());
        Check.isTrue("系统时钟单调不减", !b.isBefore(a));
    }

    private static void clock() {
        Console.section("5.7 Clock：把“现在”变成可注入的依赖");

        Clock fixed = Clock.fixed(Instant.parse("2024-03-31T12:00:00Z"), ZoneId.of("Asia/Shanghai"));
        Console.out("Clock.fixed(...).instant()", fixed.instant());
        Console.out("LocalDate.now(fixed)", LocalDate.now(fixed));
        Console.out("LocalTime.now(fixed)", LocalTime.now(fixed));
        Console.out("再取一次还是同一个时刻", fixed.instant());
        Console.out("instant 的时区", fixed.getZone());

        Clock offset = Clock.offset(Clock.systemUTC(), Duration.ofHours(8));
        Console.out("Clock.offset(UTC, +8h)", offset.instant());

        Clock tick = Clock.tick(Clock.systemUTC(), Duration.ofSeconds(1));
        Console.out("Clock.tick(1s).instant()", tick.instant());

        Console.note(
                "Clock 是抽象类，可以固定、偏移、按 tick 截断，也可以自己实现（比如从 NTP 服务取时间）。",
                "写法：把 Clock 作为构造器参数注入，生产环境传 Clock.systemUTC()，测试传 Clock.fixed(...)。");
        Console.code("LocalDate today = LocalDate.now(clock);   // 不要在业务代码里直接 now()");

        Check.eq("固定时钟的日期", LocalDate.of(2024, 3, 31), LocalDate.now(fixed));
        Check.eq("固定时钟的时间", LocalTime.of(20, 0), LocalTime.now(fixed));
        Check.eq("固定时钟不会变", fixed.instant(), fixed.instant());
    }

    private static void elapsed() {
        Console.section("5.8 计时：nanoTime 是单调时钟，currentTimeMillis 不是");

        long wallStart = System.currentTimeMillis();
        long monoStart = System.nanoTime();
        long sum = 0;
        for (int i = 0; i < 5_000_000; i++) {
            sum += i;
        }
        long monoEnd = System.nanoTime();
        long wallEnd = System.currentTimeMillis();

        Console.out("循环结果(避免被优化掉)", sum);
        Console.out("currentTimeMillis 差值", (wallEnd - wallStart) + " ms");
        Console.out("nanoTime 差值", String.format("%.3f ms", (monoEnd - monoStart) / 1_000_000.0));

        Console.note(
                "currentTimeMillis 读的是“墙上时间”，NTP 校时、用户改时间都会让它跳变，",
                "甚至可能出现负的耗时。nanoTime 是单调递增的，专门用来测耗时。");
        Console.warn("测性能用 System.nanoTime()；打时间戳、存库用 Instant.now()。");

        Check.isTrue("循环耗时非负", monoEnd - monoStart > 0);
    }

    private static void summary() {
        Console.blank();
        Console.point("Instant = 时间轴上的点，唯一“无时区”的绝对时间。");
        Console.point("它只认固定长度单位：月/年会抛 UnsupportedTemporalTypeException。");
        Console.point("业务代码里用 Clock 注入“现在”，测试才能稳定。");
        Console.point("存库、打日志、跨系统传输，首选 Instant（或 epoch 毫秒）。");
        Console.blank();
        Console.out("预告：2024-03-31T12:00Z 在北京是",
                Instant.parse("2024-03-31T12:00:00Z").atZone(ZoneId.of("Asia/Shanghai")));
    }
}
