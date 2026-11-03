package com.learn.datetime.ch14_pitfalls;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

/**
 * 第 14 章 常见坑清单：上线前拿这份清单逐条自查。
 *
 * <p>每一条都标注了「现象」和「正解」，其中几条会现场跑代码验证。
 */
public final class Ch14Pitfalls {

    private Ch14Pitfalls() {
    }

    public static void run() {
        Console.chapter(14, "17 个真实踩过的坑 —— 上线前自查清单");

        checklist();
        demoFixedOffset();
        demoDayNotAlways24Hours();
        demoMonthNotAlways30Days();
        demoServerZone();
        beforeRelease();
    }

    private static void checklist() {
        Console.section("14.1 清单");

        Console.table(
                new String[]{"#", "现象", "正解"},
                List.of(
                        new String[]{"1", "用 Date.toString() 判断日期", "它用默认时区；改用 LocalDate/Instant"},
                        new String[]{"2", "Calendar 的月份差一", "MONTH 从 0 开始；改用 Month（1 基）"},
                        new String[]{"3", "并发下日期串了、随机抛异常", "SimpleDateFormat 非线程安全；改用 DateTimeFormatter"},
                        new String[]{"4", "元旦前后数据跑到隔壁年份", "YYYY 是周历年；改用 yyyy / uuuu"},
                        new String[]{"5", "每天 86400000 毫秒当作一天", "夏令时那天只有 23/25 小时；用 plusDays"},
                        new String[]{"6", "一个月按 30 天算，账期错一天", "用 Period/plusMonths，不要用固定天数"},
                        new String[]{"7", "LocalDateTime 存库，跨时区读取错几小时", "存 Instant；或 LocalDateTime + 时区列"},
                        new String[]{"8", "本地跑对、上线差 8 小时", "JVM 默认时区不同；始终显式传 ZoneId"},
                        new String[]{"9", "定时任务在夏令时那天跑两次/漏一次", "gap 与 overlap 未处理；改用 Instant 或 UTC"},
                        new String[]{"10", "Timestamp 存进去少了纳秒", "getTime() 只有毫秒；用 toInstant()/getNanos()"},
                        new String[]{"11", "Date 作为 Map key 查不到", "Date 可变；改用 Instant/LocalDate"},
                        new String[]{"12", "时区 ID 拼错却毫无报错", "TimeZone.getTimeZone 静默返回 GMT；改用 ZoneId.of"},
                        new String[]{"13", "两个“同一时刻”的 ZonedDateTime 不相等", "equals 还比时区；用 isEqual"},
                        new String[]{"14", "统计耗时出现负数", "currentTimeMillis 会跳；用 nanoTime"},
                        new String[]{"15", "25 小时算成 1 天还是 2 天说不清", "toDays() 是截断；要精确值自己算"},
                        new String[]{"16", "“两个月后”和“60 天后”结果不同", "日历加法和物理时长是两回事"},
                        new String[]{"17", "某些国家 00:00 的会议时间对不上", "当地 00:00 可能不存在；用 atStartOfDay(zone)"}
                ));
    }

    private static void demoFixedOffset() {
        Console.section("14.2 坑：把时区写死成 +10:00 / +08:00");

        ZoneOffset fixedPlus10 = ZoneOffset.ofHours(10);
        ZoneId sydney = ZoneId.of("Australia/Sydney");
        Instant summer = Instant.parse("2026-01-15T00:00:00Z"); // 悉尼夏令时，实际 +11:00

        Console.out("固定 +10:00 显示", summer.atOffset(fixedPlus10));
        Console.out("悉尼规则显示", summer.atZone(sydney));
        Console.note(
                "固定偏移永远不会有夏令时，所以夏天整整差 1 小时。",
                "偏移是“某一刻的时差”，时区才是“一套带历史的规则”。");

        Check.eq("固定偏移是 +10:00", ZoneOffset.ofHours(10), summer.atOffset(fixedPlus10).getOffset());
        Check.eq("悉尼夏令时是 +11:00", ZoneOffset.ofHours(11), summer.atZone(sydney).getOffset());
    }

    private static void demoDayNotAlways24Hours() {
        Console.section("14.3 坑：一天永远是 24 小时吗？");

        ZoneId sydney = ZoneId.of("Australia/Sydney");
        LocalDate dstDay = LocalDate.of(2026, 10, 4); // 前拨，只有 23 小时
        Instant start = dstDay.atStartOfDay(sydney).toInstant();
        Instant end = dstDay.plusDays(1).atStartOfDay(sydney).toInstant();

        Console.out("2026-10-04 这一天有多长", Duration.between(start, end));
        Console.out("折合小时", Duration.between(start, end).toHours());
        Console.note(
                "所以“加一天”和“加 86400 秒”不是一回事：",
                "LocalDate.plusDays 走日历，Instant.plusSeconds 走物理时长。");

        Check.eq("这一天只有 23 小时", 23L, Duration.between(start, end).toHours());
        Check.isTrue("86400000 毫秒不等于这一天",
                Duration.between(start, end).toMillis() != 86_400_000L);
    }

    private static void demoMonthNotAlways30Days() {
        Console.section("14.4 坑：一个月不是 30 天");

        LocalDate jan31 = LocalDate.of(2024, 1, 31);

        Console.out("2024-01-31 plusMonths(1)", jan31.plusMonths(1));
        Console.out("2024-01-31 plusDays(30)", jan31.plusDays(30));
        Console.out("2024-01-31 plus(Period.ofMonths(1))", jan31.plus(java.time.Period.ofMonths(1)));

        Console.note(
                "plusMonths 是“日历语义”：先翻月，再把日钳制到月末；",
                "plusDays(30) 是“物理语义”：往后数 30 天。两者结果不同。");

        Check.isTrue("两种算法结果不同", !jan31.plusMonths(1).equals(jan31.plusDays(30)));
        Check.eq("加一个月 = 2-29", LocalDate.of(2024, 2, 29), jan31.plusMonths(1));
        Check.eq("加 30 天 = 3-01", LocalDate.of(2024, 3, 1), jan31.plusDays(30));
    }

    private static void demoServerZone() {
        Console.section("14.5 坑：服务器时区和你不一样");

        Instant instant = Instant.parse("2024-03-31T16:30:00Z");
        Console.out("同一瞬间在 UTC", instant);
        Console.out("同一瞬间在东京", instant.atZone(ZoneId.of("Asia/Tokyo")));
        Console.out("同一瞬间在纽约", instant.atZone(ZoneId.of("America/New_York")));

        Console.note(
                "同一份数据，在东京服务器上是“4 月 1 日”，在纽约服务器上还是“3 月 31 日”。",
                "如果代码里用 LocalDate.now() 判断“今天”，结果就会随部署机房漂移。");
        Console.point("对策：容器里固定 TZ=UTC，所有“今天/现在”都从 Clock 注入。");

        Check.eq("东京已是 4 月 1 日", 4, instant.atZone(ZoneId.of("Asia/Tokyo")).getMonthValue());
        Check.eq("纽约还是 3 月 31 日", 3, instant.atZone(ZoneId.of("America/New_York")).getMonthValue());
    }

    private static void beforeRelease() {
        Console.section("14.6 上线前自查（逐条打勾）");

        Console.table(
                new String[]{"检查项", "怎么做"},
                List.of(
                        new String[]{"时区是否显式", "grep 代码里的 now()/of()，确认每个都带了 ZoneId/Clock"},
                        new String[]{"类型选对了吗", "时刻 -> Instant；日历日 -> LocalDate；钟面 -> LocalDateTime"},
                        new String[]{"格式是否标准", "对外一律 ISO-8601；年份写 uuuu"},
                        new String[]{"解析是否严格", "withResolverStyle(STRICT)，不要默认 SMART"},
                        new String[]{"并发是否安全", "不共享 SimpleDateFormat / Calendar；Formatter 做常量"},
                        new String[]{"夏令时是否考虑", "定时任务用 UTC 或 Instant；cross-day 用 plusDays"},
                        new String[]{"数据库列类型", "时刻用 TIMESTAMPTZ 或 UTC TIMESTAMP + Instant"},
                        new String[]{"边界测试", "2 月 29 日、12 月 31 日 23:59、DST 当天、闰秒前后"}
                ));

        Console.blank();
        Console.point("最后一条经验：凡是“日期 + 时区”同时出现的需求，");
        Console.point("先在纸上画清楚“这个时间点是谁的墙上时间”，再决定用哪个类型。");
        Console.point("类型选对了，后面 90% 的 bug 根本不会出现。");

        // 顺手证明几个“看起来等价其实不等价”的组合
        LocalDate d = LocalDate.of(2024, 3, 31);
        Check.eq("本月最后一天 = 3-31", d, d.with(TemporalAdjusters.lastDayOfMonth()));
        Check.eq("下个月第一天 = 4-01", LocalDate.of(2024, 4, 1), d.with(TemporalAdjusters.firstDayOfNextMonth()));
        Check.eq("2024-03-31 是周日", DayOfWeek.SUNDAY, d.getDayOfWeek());
        Check.eq("两个 Instant 相差 8 小时", 8L,
                ChronoUnit.HOURS.between(Instant.EPOCH, Instant.parse("1970-01-01T08:00:00Z")));
        Check.eq("OffsetDateTime 与 ZonedDateTime 的瞬间相同",
                OffsetDateTime.of(2024, 3, 31, 12, 0, 0, 0, ZoneOffset.ofHours(8)).toInstant(),
                ZonedDateTime.of(2024, 3, 31, 12, 0, 0, 0, ZoneId.of("Asia/Shanghai")).toInstant());
    }
}
