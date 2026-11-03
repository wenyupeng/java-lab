package com.learn.datetime.ch06_local;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Month;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

/**
 * 第 6 章 LocalDate / LocalTime / LocalDateTime：没有时区的“墙上时间”。
 *
 * <p>学习目标：
 * <ol>
 *   <li>搞清楚三个类型各自携带哪些字段；</li>
 *   <li>体会不可变性：所有 plus/with 都返回新对象；</li>
 *   <li>掌握“月末钳制”规则（1 月 31 日 + 1 月 = 2 月 29 日）；</li>
 *   <li>知道它们适合存“生日、账单日、营业时间”这类与时区无关的概念。</li>
 * </ol>
 */
public final class Ch06LocalTypes {

    private Ch06LocalTypes() {
    }

    public static void run() {
        Console.chapter(6, "LocalDate / LocalTime / LocalDateTime —— 没有时区的墙上时间");

        roles();
        create();
        fields();
        arithmetic();
        immutability();
        endOfMonth();
        localTime();
        localDateTime();
        compareAndBounds();
        summary();
    }

    private static void roles() {
        Console.section("6.1 三个类型的分工");

        Console.table(
                new String[]{"类型", "携带的字段", "例子", "典型用途"},
                java.util.List.of(
                        new String[]{"LocalDate", "年 月 日", "2024-03-31", "生日、账单日、合同日期"},
                        new String[]{"LocalTime", "时 分 秒 纳秒", "13:45:30.123", "营业时间、闹钟、排班"},
                        new String[]{"LocalDateTime", "年 月 日 时 分 秒 纳秒", "2024-03-31T13:45:30", "用户本地的预约时间"}
                ));

        Console.warn("它们的名字里没有“时区”，所以它们无法定位到时间轴上的某一点。");
        Console.note(
                "同样是 2024-03-31T12:00，在北京和伦敦是两个不同的时刻。",
                "LocalDateTime 只描述“钟面上显示什么”，不描述“那是何时”。");
    }

    private static void create() {
        Console.section("6.2 创建 LocalDate");

        Console.out("LocalDate.now()", LocalDate.now());
        Console.out("LocalDate.of(2024, 3, 31)", LocalDate.of(2024, 3, 31));
        Console.out("LocalDate.of(2024, Month.MARCH, 31)", LocalDate.of(2024, Month.MARCH, 31));
        Console.out("LocalDate.parse(\"2024-03-31\")", LocalDate.parse("2024-03-31"));
        Console.out("LocalDate.ofYearDay(2024, 91)", LocalDate.ofYearDay(2024, 91));
        Console.out("LocalDate.ofEpochDay(19723)", LocalDate.ofEpochDay(19723));

        Console.note("parse 默认使用 ISO-8601 格式（yyyy-MM-dd），不需要显式给 formatter。");

        Check.thrown("2023-02-29 不存在", DateTimeException.class, () -> LocalDate.of(2023, 2, 29));
        Check.thrown("13 月不存在", DateTimeException.class, () -> LocalDate.of(2024, 13, 1));
        Check.eq("ofYearDay(2024, 91)", LocalDate.of(2024, 3, 31), LocalDate.ofYearDay(2024, 91));
    }

    private static void fields() {
        Console.section("6.3 读字段：全部是 1 基，终于不用 ±1 了");

        LocalDate d = LocalDate.of(2024, 3, 31);
        Console.out("getYear()", d.getYear());
        Console.out("getMonth()", d.getMonth());
        Console.out("getMonthValue()", d.getMonthValue());
        Console.out("getDayOfMonth()", d.getDayOfMonth());
        Console.out("getDayOfWeek()", d.getDayOfWeek());
        Console.out("getDayOfYear()", d.getDayOfYear());
        Console.out("lengthOfMonth()", d.lengthOfMonth());
        Console.out("lengthOfYear()", d.lengthOfYear());
        Console.out("isLeapYear()", d.isLeapYear());
        Console.out("toEpochDay()", d.toEpochDay());

        Console.note(
                "getMonth() 返回枚举 Month.MARCH（1 基），不是 Calendar 的 2；",
                "getDayOfWeek() 返回枚举 DayOfWeek.SUNDAY（周一=1、周日=7），不是 0。",
                "跟第 2 章的 Calendar 对照着看，就知道新 API 修掉了多少坑。");

        Check.eq("月份是枚举", Month.MARCH, d.getMonth());
        Check.eq("月份值 1 基", 3, d.getMonthValue());
        Check.eq("星期是枚举", DayOfWeek.SUNDAY, d.getDayOfWeek());
        Check.eq("3 月有 31 天", 31, d.lengthOfMonth());
    }

    private static void arithmetic() {
        Console.section("6.4 运算：plus / minus / with");

        LocalDate d = LocalDate.of(2024, 3, 31);
        Console.out("plusDays(1)", d.plusDays(1));
        Console.out("plusWeeks(1)", d.plusWeeks(1));
        Console.out("plusMonths(1)", d.plusMonths(1));
        Console.out("plusYears(1)", d.plusYears(1));
        Console.out("minusDays(31)", d.minusDays(31));
        Console.out("withYear(2025)", d.withYear(2025));
        Console.out("withMonth(12)", d.withMonth(12));
        Console.out("withDayOfMonth(1)", d.withDayOfMonth(1));
        Console.out("with(TemporalAdjusters.lastDayOfMonth())", d.with(TemporalAdjusters.lastDayOfMonth()));

        Console.out("ChronoUnit.DAYS.between(3/1, 3/31)", ChronoUnit.DAYS.between(LocalDate.of(2024, 3, 1), d));
        Console.out("d.until(2024-12-31)", d.until(LocalDate.of(2024, 12, 31)));

        Check.eq("withMonth(12) 的日期", LocalDate.of(2024, 12, 31), d.withMonth(12));
        Check.eq("withMonth(4) 会钳制到 4-30", LocalDate.of(2024, 4, 30), d.withMonth(4));
        Check.thrown("withDayOfMonth 越界则抛异常", DateTimeException.class,
                () -> LocalDate.of(2024, 4, 1).withDayOfMonth(31));

        Console.note(
                "注意 with 系列并不统一：withMonth/withYear 会把“日”钳制到目标月的月末，",
                "而 withDayOfMonth 越界会直接抛 DateTimeException。");
    }

    private static void immutability() {
        Console.section("6.5 不可变：每一次“修改”都是新对象");

        LocalDate d = LocalDate.of(2024, 3, 31);
        LocalDate next = d.plusDays(1);

        Console.out("原对象 d", d);
        Console.out("d.plusDays(1)", next);
        Console.out("d 变了吗", d.equals(LocalDate.of(2024, 3, 31)));
        Console.out("d == next 吗", d == next);

        Console.note(
                "java.time 里的类型全部是 immutable（final 类 + final 字段），",
                "所以它们天然线程安全、可以自由共享、可以放心当 Map 的 key。",
                "这也是它相对 Date/Calendar 最大的改进之一。");

        Check.isFalse("原对象未被修改", d.equals(next));
        Check.eq("原对象仍是 3 月 31 日", LocalDate.of(2024, 3, 31), d);
    }

    private static void endOfMonth() {
        Console.section("6.6 月末钳制：加一个月，日期会被“压”到月末");

        LocalDate jan31 = LocalDate.of(2024, 1, 31);
        Console.out("2024-01-31 plusMonths(1)", jan31.plusMonths(1));
        Console.out("2024-01-31 plusMonths(2)", jan31.plusMonths(2));
        Console.out("2024-01-31 plusMonths(3)", jan31.plusMonths(3));
        Console.out("2024-02-29 plusYears(1)", LocalDate.of(2024, 2, 29).plusYears(1));

        Console.note(
                "规则：先加月/年，再把“日”钳制到目标月份的最大天数（不会溢出到下个月）。",
                "所以 1-31 +1 月 = 2-29（闰年）或 2-28（平年）。",
                "这与“加 30 天”完全不是一回事 —— 后者是物理时长，前者是日历规则。");

        Check.eq("1-31 +1 月 = 2-29", LocalDate.of(2024, 2, 29), jan31.plusMonths(1));
        Check.eq("2-29 +1 年 = 2-28", LocalDate.of(2025, 2, 28), LocalDate.of(2024, 2, 29).plusYears(1));
        Check.eq("加 30 天则不同", LocalDate.of(2024, 3, 1), jan31.plusDays(30));
    }

    private static void localTime() {
        Console.section("6.7 LocalTime：一天之内的时间，纳秒精度");

        LocalTime t = LocalTime.of(13, 45, 30, 123_456_789);
        Console.out("LocalTime.of(13,45,30,123456789)", t);
        Console.out("getHour / getMinute / getSecond / getNano", t.getHour() + " / " + t.getMinute()
                + " / " + t.getSecond() + " / " + t.getNano());
        Console.out("toSecondOfDay()", t.toSecondOfDay());
        Console.out("toNanoOfDay()", t.toNanoOfDay());
        Console.out("ofSecondOfDay(49530)", LocalTime.ofSecondOfDay(49530));
        Console.out("LocalTime.MIDNIGHT", LocalTime.MIDNIGHT);
        Console.out("LocalTime.NOON", LocalTime.NOON);
        Console.out("LocalTime.MAX", LocalTime.MAX);

        Console.out("23:00 plusHours(2)", LocalTime.of(23, 0).plusHours(2));
        Console.out("truncatedTo(MINUTES)", t.truncatedTo(ChronoUnit.MINUTES));
        Console.out("withNano(0)", t.withNano(0));

        Console.note(
                "LocalTime 在 24 小时处回绕：23:00 + 2h = 01:00，不涉及日期。",
                "如果业务上“加班到凌晨”需要跨日，就必须用 LocalDateTime 或 Duration。");

        Check.eq("跨午夜回绕", LocalTime.of(1, 0), LocalTime.of(23, 0).plusHours(2));
        Check.thrown("25 点不存在", DateTimeException.class, () -> LocalTime.of(25, 0));
        Check.eq("toSecondOfDay", 49530, t.toSecondOfDay());
    }

    private static void localDateTime() {
        Console.section("6.8 LocalDateTime：日期 + 时间，仍然没有时区");

        LocalDate date = LocalDate.of(2024, 3, 31);
        LocalTime time = LocalTime.of(23, 59, 59, 999_999_999);
        LocalDateTime ldt = LocalDateTime.of(date, time);

        Console.out("of(date, time)", ldt);
        Console.out("date.atTime(time)", date.atTime(time));
        Console.out("ldt.toLocalDate()", ldt.toLocalDate());
        Console.out("ldt.toLocalTime()", ldt.toLocalTime());
        Console.out("plusNanos(1)", ldt.plusNanos(1));
        Console.out("plusHours(1)", ldt.plusHours(1));
        Console.out("atZone(Asia/Shanghai)", ldt.atZone(java.time.ZoneId.of("Asia/Shanghai")));

        Console.out("MonthDay.of(2, 29).atYear(2024)", MonthDay.of(2, 29).atYear(2024));

        Console.note(
                "LocalDateTime 是最容易被滥用的类型：",
                "它看着像“一个时间”，但换到另一个时区就完全不是同一个时刻。",
                "跨时区传输、存数据库、记录“发生时刻”，都应该用 Instant/OffsetDateTime。");

        Check.eq("进位到第二天", LocalDateTime.of(2024, 4, 1, 0, 0), ldt.plusNanos(1));
    }

    private static void compareAndBounds() {
        Console.section("6.9 比较与边界");

        LocalDate a = LocalDate.of(2024, 3, 31);
        LocalDate b = LocalDate.of(2024, 4, 1);

        Console.out("a.isBefore(b)", a.isBefore(b));
        Console.out("a.isAfter(b)", a.isAfter(b));
        Console.out("a.compareTo(b)", a.compareTo(b));
        Console.out("a.isEqual(b)", a.isEqual(b));

        Console.out("LocalDate.MIN", LocalDate.MIN);
        Console.out("LocalDate.MAX", LocalDate.MAX);
        Console.out("LocalDate.now()", LocalDate.now());
        Console.out("LocalDateTime.MAX", LocalDateTime.MAX);

        Console.note(
                "自然顺序（compareTo）是按年→月→日→时→分→秒→纳秒逐字段比较，",
                "所以 LocalDate/LocalDateTime 可以直接放进 TreeMap 或排序。");

        Check.isTrue("3/31 早于 4/1", a.isBefore(b));
        Check.isTrue("compareTo 为负", a.compareTo(b) < 0);
        Check.eq("MAX 的年份", 999_999_999, LocalDate.MAX.getYear());
    }

    private static void summary() {
        Console.blank();
        Console.point("LocalDate / LocalTime / LocalDateTime = 墙上时间，不含时区，不可变。");
        Console.point("月份、星期都改成 1 基的枚举，Calendar 那套 ±1 的坑消失了。");
        Console.point("加“月/年”会钳制到月末；加“天/小时”才是物理时长。");
        Console.point("要定位到时间轴上的某一点，必须补上时区 —— 见第 7 章。");
    }
}
