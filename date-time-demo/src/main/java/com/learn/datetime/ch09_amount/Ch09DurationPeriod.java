package com.learn.datetime.ch09_amount;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.time.temporal.UnsupportedTemporalTypeException;
import java.util.List;

/**
 * 第 9 章 Duration / Period / ChronoUnit：两段时间的度量。
 *
 * <p>学习目标：
 * <ol>
 *   <li>一句话分清 Duration（物理时长，按秒）和 Period（日历跨度，按年月日）；</li>
 *   <li>知道 toDays/toHours 是“截断”，不是四舍五入；</li>
 *   <li>看懂 PT1H30M / P1Y2M3D 这种 ISO-8601 写法；</li>
 *   <li>踩到 Period.between 的“月末钳制”和 LocalTime 跨午夜的负时长。</li>
 * </ol>
 */
public final class Ch09DurationPeriod {

    private Ch09DurationPeriod() {
    }

    public static void run() {
        Console.chapter(9, "Duration / Period / ChronoUnit —— 量一段时间");

        difference();
        durationCreate();
        durationMath();
        periodCreate();
        periodBetween();
        normalize();
        chronoUnit();
        pitfalls();
        summary();
    }

    private static void difference() {
        Console.section("9.1 Duration 和 Period 不是一回事");

        Console.table(
                new String[]{"", "Duration", "Period"},
                List.of(
                        new String[]{"度量对象", "时间长度（物理）", "日历跨度（人类）"},
                        new String[]{"内部字段", "秒 + 纳秒", "年 + 月 + 日"},
                        new String[]{"ISO 写法", "PT1H30M", "P1Y2M3D"},
                        new String[]{"能否加减到", "Instant / LocalTime / LocalDateTime", "LocalDate / LocalDateTime"},
                        new String[]{"1 天等于", "永远 24 小时", "日历上的 1 天（可能 23/25 小时）"},
                        new String[]{"典型用途", "超时、缓存 TTL、耗时", "账期、保修期、年龄"}
                ));

        Console.point("记法：Duration 用 P-T 里的 T（Time），Period 用 P 后面直接跟年月日。");
    }

    private static void durationCreate() {
        Console.section("9.2 Duration：创建与拆解");

        Duration d = Duration.ofMinutes(90);
        Console.out("Duration.ofMinutes(90)", d);
        Console.out("getSeconds()", d.getSeconds());
        Console.out("getNano()", d.getNano());
        Console.out("toMinutes()", d.toMinutes());
        Console.out("toHours()（截断）", d.toHours());
        Console.out("toMillis()", d.toMillis());

        Console.out("Duration.ofSeconds(90)", Duration.ofSeconds(90));
        Console.out("Duration.ofHours(50)", Duration.ofHours(50));
        Console.out("Duration.ofHours(50).toDays()", Duration.ofHours(50).toDays());
        Console.out("Duration.ofHours(50).toDaysPart()", Duration.ofHours(50).toDaysPart());
        Console.out("Duration.ofHours(50).toHoursPart()", Duration.ofHours(50).toHoursPart());
        Console.out("Duration.parse(\"PT1H30M\")", Duration.parse("PT1H30M"));
        Console.out("Duration.parse(\"P2DT3H\")", Duration.parse("P2DT3H"));
        Console.out("Duration.ZERO", Duration.ZERO);
        Console.out("Duration.between(LocalTime 09:00, 17:30)",
                Duration.between(LocalTime.of(9, 0), LocalTime.of(17, 30)));

        Console.note(
                "toString 只会把“秒”进位到分和时，不会进位到天：",
                "Duration.ofHours(50) 打印成 PT50H，而不是 P2DT2H。",
                "toDays() 用整除，所以 50 小时 = 2 天（余下的 2 小时被丢掉）。");

        Check.eq("90 分钟 = PT1H30M", "PT1H30M", d.toString());
        Check.eq("toHours 截断", 1L, d.toHours());
        Check.eq("50 小时 = 2 天", 2L, Duration.ofHours(50).toDays());
        Check.eq("时长进位到分秒", "PT1M30S", Duration.ofSeconds(90).toString());
    }

    private static void durationMath() {
        Console.section("9.3 Duration 运算与符号");

        Duration d = Duration.ofMinutes(90);
        Console.out("plusHours(1)", d.plusHours(1));
        Console.out("multipliedBy(2)", d.multipliedBy(2));
        Console.out("dividedBy(2)", d.dividedBy(2));
        Console.out("negated()", d.negated());
        Console.out("Duration.ofMinutes(-90).abs()", Duration.ofMinutes(-90).abs());
        Console.out("isNegative()", d.negated().isNegative());
        Console.out("isZero()", Duration.ZERO.isZero());
        Console.out("compareTo", d.compareTo(Duration.ofHours(2)));

        Console.out("Instant 加 Duration",
                java.time.Instant.parse("2024-03-31T12:00:00Z").plus(d));
        Console.out("LocalDateTime 加 Duration",
                LocalDateTime.of(2024, 3, 31, 12, 0).plus(d));

        Check.eq("90 分钟 + 1 小时", "PT2H30M", d.plusHours(1).toString());
        Check.eq("乘以 2", "PT3H", d.multipliedBy(2).toString());
        Check.isTrue("90 分钟小于 2 小时", d.compareTo(Duration.ofHours(2)) < 0);
    }

    private static void periodCreate() {
        Console.section("9.4 Period：创建与拆解");

        Period p = Period.of(1, 2, 3);
        Console.out("Period.of(1, 2, 3)", p);
        Console.out("getYears / getMonths / getDays", p.getYears() + " / " + p.getMonths() + " / " + p.getDays());
        Console.out("Period.parse(\"P1Y2M3D\")", Period.parse("P1Y2M3D"));
        Console.out("Period.ofDays(30)", Period.ofDays(30));
        Console.out("Period.ZERO", Period.ZERO);
        Console.out("2024-03-31 plus(P1M1D)", LocalDate.of(2024, 3, 31).plus(Period.of(0, 1, 1)));
        Console.out("multipliedBy(2)", p.multipliedBy(2));
        Console.out("negated()", p.negated());

        Console.note(
                "注意 Period.ofDays(30) 和 Duration.ofDays(30) 完全是两码事：",
                "前者是“日历上翻 30 页”，后者是“720 小时”。在夏令时地区两者会差 1 小时。");

        Check.eq("toString", "P1Y2M3D", p.toString());
        Check.eq("月份字段", 2, p.getMonths());
        Check.eq("乘以 2", "P2Y4M6D", p.multipliedBy(2).toString());
    }

    private static void periodBetween() {
        Console.section("9.5 Period.between：先补月、再补日（会钳制）");

        LocalDate jan31 = LocalDate.of(2024, 1, 31);
        LocalDate mar01 = LocalDate.of(2024, 3, 1);

        Console.out("between(2024-01-31, 2024-03-01)", Period.between(jan31, mar01));
        Console.out("between(2024-01-31, 2024-02-29)", Period.between(jan31, LocalDate.of(2024, 2, 29)));
        Console.out("between(2024-03-01, 2024-01-31)", Period.between(mar01, jan31));
        Console.out("between(2024-01-01, 2025-01-01)", Period.between(LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1)));

        Console.note(
                "Period.between 的算法：先算出整月数，再算剩余天数。",
                "2024-01-31 → 2024-03-01：+1 月会钳制到 2-29，再加 1 天到 3-01，所以是 P1M1D。",
                "这就是为什么“两个月零一天”听起来对，实际日期却不一定是直觉的那天。");

        Check.eq("P1M1D", "P1M1D", Period.between(jan31, mar01).toString());
        Check.eq("正好一年", "P1Y", Period.between(LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1)).toString());
        Check.isTrue("反向是负数", Period.between(mar01, jan31).isNegative());
    }

    private static void normalize() {
        Console.section("9.6 normalized()：只把“月”并进“年”，不碰“天”");

        Console.out("Period.of(1, 14, 3).normalized()", Period.of(1, 14, 3).normalized());
        Console.out("Period.of(0, 13, 0).normalized()", Period.of(0, 13, 0).normalized());
        Console.out("Period.ofDays(365).normalized()", Period.ofDays(365).normalized());
        Console.out("Period.of(0, 0, 400).normalized()", Period.of(0, 0, 400).normalized());

        Console.note(
                "normalized() 只做一件事：把 12 个月换成 1 年。",
                "它绝不会把 365 天换成 1 年 —— 因为“天”受闰年和夏令时影响，换算并不唯一。",
                "所以别指望 Period.ofDays(365).normalized() 变成 P1Y。");

        Check.eq("14 个月 = 1 年 2 月", "P2Y2M3D", Period.of(1, 14, 3).normalized().toString());
        Check.eq("天不会被折算成年", "P365D", Period.ofDays(365).normalized().toString());
    }

    private static void chronoUnit() {
        Console.section("9.7 ChronoUnit.between：直接要一个整数值");

        LocalDate a = LocalDate.of(2024, 1, 31);
        LocalDate b = LocalDate.of(2024, 3, 1);

        Console.out("DAYS.between", ChronoUnit.DAYS.between(a, b));
        Console.out("WEEKS.between", ChronoUnit.WEEKS.between(a, b));
        Console.out("MONTHS.between", ChronoUnit.MONTHS.between(a, b));
        Console.out("YEARS.between(2024-01-01, 2025-01-01)",
                ChronoUnit.YEARS.between(LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1)));
        Console.out("HOURS.between(LocalTime 09:00, 17:30)",
                ChronoUnit.HOURS.between(LocalTime.of(9, 0), LocalTime.of(17, 30)));

        Console.table(
                new String[]{"需求", "用什么", "返回"},
                List.of(
                        new String[]{"相差几天", "ChronoUnit.DAYS.between", "long"},
                        new String[]{"相差几个月", "ChronoUnit.MONTHS.between", "long"},
                        new String[]{"相差几年几月几日", "Period.between", "Period"},
                        new String[]{"相差几小时几分", "Duration.between", "Duration"}
                ));

        Check.eq("1-31 到 3-1 共 30 天", 30L, ChronoUnit.DAYS.between(a, b));
        Check.eq("整月数只有 1", 1L, ChronoUnit.MONTHS.between(a, b));
    }

    private static void pitfalls() {
        Console.section("9.8 三个必须踩过的坑");

        Console.point("坑 1：LocalTime 跨午夜的差值是负数");
        Duration acrossMidnight = Duration.between(LocalTime.of(23, 0), LocalTime.of(1, 0));
        Console.out("between(23:00, 01:00)", acrossMidnight);
        Console.warn("LocalTime 只知道钟面，不知道日期，所以它算出来是 -22 小时。");
        Console.note("跨日请用 LocalDateTime 或 Instant 计算。");
        Check.eq("负 22 小时", -22L, acrossMidnight.toHours());

        Console.blank();
        Console.point("坑 2：Duration 不能对 LocalDate 求差");
        Check.thrown("Duration.between(LocalDate, LocalDate)", UnsupportedTemporalTypeException.class,
                () -> Duration.between(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 3, 1)));
        Console.note("LocalDate 没有“秒”这个精度，Duration 需要秒/纳秒，所以拒绝。");

        Console.blank();
        Console.point("坑 3：把 Period 的“月”当固定 30 天");
        Console.out("2024-01-31 plus(Period.ofMonths(1))", LocalDate.of(2024, 1, 31).plusMonths(1));
        Console.out("2024-02-29 plus(Period.ofMonths(1))", LocalDate.of(2024, 2, 29).plusMonths(1));
        Console.out("2024-01-31 plusDays(30)", LocalDate.of(2024, 1, 31).plusDays(30));
        Console.warn("“一个月”不是一个固定长度，永远不要用 30*24*3600*1000 去代替它。");
    }

    private static void summary() {
        Console.blank();
        Console.point("Duration = 秒+纳秒，物理时长；Period = 年月日，日历跨度。");
        Console.point("toXxx() 一律截断；要精确值就用 getSeconds()/getNano() 自己算。");
        Console.point("Period.between 会先加月再补日，月末日期要特别小心。");
        Console.point("只要一个整数结果就用 ChronoUnit.between，要结构化结果用 Period/Duration。");
    }
}
