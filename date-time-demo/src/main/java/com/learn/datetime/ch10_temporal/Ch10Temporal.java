package com.learn.datetime.ch10_temporal;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.time.temporal.JulianFields;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalAdjuster;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.TemporalQueries;
import java.time.temporal.ValueRange;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 第 10 章 java.time.temporal：字段、单位、范围、调节器。
 *
 * <p>这是 java.time 的“元模型”层：前面所有类型都是靠这一层的接口拼起来的。
 * 学习目标：
 * <ol>
 *   <li>分清 ChronoField（字段，如“月”）和 ChronoUnit（单位，如“个月”）；</li>
 *   <li>会用 ValueRange 做范围校验；</li>
 *   <li>掌握 TemporalAdjusters 全家桶，能写出“本月最后一个周五”这种代码；</li>
 *   <li>知道“一年中的第几周”必须指定 WeekFields，否则结果不可移植。</li>
 * </ol>
 */
public final class Ch10Temporal {

    private Ch10Temporal() {
    }

    public static void run() {
        Console.chapter(10, "temporal 包 —— 字段、单位、范围与调节器");

        chronoField();
        valueRange();
        chronoUnit();
        adjusters();
        customAdjuster();
        queries();
        weekFields();
        isoFields();
        julianFields();
        support();
    }

    private static void chronoField() {
        Console.section("10.1 ChronoField：字段的元信息");

        ChronoField f = ChronoField.DAY_OF_MONTH;
        Console.out("name", f.name());
        Console.out("getBaseUnit()", f.getBaseUnit());
        Console.out("getRangeUnit()", f.getRangeUnit());
        Console.out("range()", f.range());
        Console.out("isDateBased()", f.isDateBased());
        Console.out("isTimeBased()", f.isTimeBased());
        Console.out("getDisplayName(Locale.CHINA)", f.getDisplayName(Locale.CHINA));

        Console.note(
                "ChronoField 是“字段”：年、月、日、时、分、秒、星期、纪元……共几十个。",
                "它回答的是“我要读写哪一个格子”的问题。",
                "字段名不随 Locale 变化（getDisplayName 仍返回英文标识）。");

        LocalDate d = LocalDate.of(2024, 3, 31);
        Console.out("d.getLong(EPOCH_DAY)", d.getLong(ChronoField.EPOCH_DAY));
        Console.out("d.get(DAY_OF_WEEK)", d.get(ChronoField.DAY_OF_WEEK));
        Console.out("LocalDate.of(2024,3,31).with(DAY_OF_MONTH, 1)", d.with(ChronoField.DAY_OF_MONTH, 1));

        Console.point("能用 getYear()/getMonth() 这种具名方法，就别用 get(ChronoField)。");

        Check.eq("DAY_OF_WEEK 周日=7", 7, d.get(ChronoField.DAY_OF_WEEK));
        Check.eq("EPOCH_DAY", 19813L, d.getLong(ChronoField.EPOCH_DAY));
    }

    private static void valueRange() {
        Console.section("10.2 ValueRange：这个字段允许哪些值");

        ValueRange monthRange = ChronoField.MONTH_OF_YEAR.range();
        Console.out("MONTH_OF_YEAR.range()", monthRange);
        Console.out("  isFixed()", monthRange.isFixed());
        Console.out("  getMinimum() / getMaximum()", monthRange.getMinimum() + " / " + monthRange.getMaximum());

        ValueRange dayRange = ChronoField.DAY_OF_MONTH.range();
        Console.out("DAY_OF_MONTH.range()", dayRange);
        Console.out("  getLargestMinimum() / getSmallestMaximum()",
                dayRange.getLargestMinimum() + " / " + dayRange.getSmallestMaximum());

        Console.out("LocalDate.range(DAY_OF_MONTH)", LocalDate.of(2024, 2, 1).range(ChronoField.DAY_OF_MONTH));

        Console.note(
                "注意 \"1 - 28/31\" 这种写法：最小 1，最大可能是 28 也可能是 31，",
                "getMaximum() 给上界 31，getSmallestMaximum() 给下界 28。");

        Check.isTrue("月份范围固定 1~12", monthRange.isFixed());
        Check.isFalse("日期范围不固定", dayRange.isFixed());
        Check.thrown("32 号非法", DateTimeException.class, () -> ChronoField.DAY_OF_MONTH.checkValidValue(32));
        Check.thrown("13 月非法", DateTimeException.class, () -> ChronoField.MONTH_OF_YEAR.checkValidValue(13));
    }

    private static void chronoUnit() {
        Console.section("10.3 ChronoUnit：单位的元信息与“估算时长”");

        List<String[]> rows = new ArrayList<>();
        for (ChronoUnit u : new ChronoUnit[]{
                ChronoUnit.NANOS, ChronoUnit.MILLIS, ChronoUnit.SECONDS, ChronoUnit.MINUTES,
                ChronoUnit.HOURS, ChronoUnit.HALF_DAYS, ChronoUnit.DAYS, ChronoUnit.WEEKS,
                ChronoUnit.MONTHS, ChronoUnit.YEARS, ChronoUnit.DECADES}) {
            rows.add(new String[]{
                    u.name(),
                    String.valueOf(u.getDuration()),
                    u.isDateBased() ? "日期" : (u.isTimeBased() ? "时间" : "两者"),
                    u.isDurationEstimated() ? "是（估算）" : "否（精确）"
            });
        }
        Console.table(new String[]{"单位", "getDuration()", "类型", "时长是否估算"}, rows);

        Console.note(
                "NANOS ~ HOURS 是精确的；DAYS 及以上都被标记为“估算”。",
                "原因很反直觉：一天在有夏令时的时区里可能是 23 或 25 小时，",
                "所以“1 天”不能无条件换算成 86400 秒。Duration.ofDays(1) 本身仍是 24 小时，",
                "但把它当“日历单位”加到 ZonedDateTime 上时，语义就变了。");

        Check.isTrue("DAYS 也算估算（夏令时）", ChronoUnit.DAYS.isDurationEstimated());
        Check.isFalse("HOURS 是精确的", ChronoUnit.HOURS.isDurationEstimated());
        Check.isTrue("MONTHS 是估算", ChronoUnit.MONTHS.isDurationEstimated());
        Check.eq("一天 86400 秒", 86400L, ChronoUnit.DAYS.getDuration().getSeconds());
    }

    private static void adjusters() {
        Console.section("10.4 TemporalAdjusters：日期调整器全家桶");

        LocalDate d = LocalDate.of(2024, 3, 31); // 周日
        Console.out("起点", d + " (" + d.getDayOfWeek() + ")");

        Console.table(
                new String[]{"调节器", "结果"},
                List.of(
                        new String[]{"firstDayOfMonth()", d.with(TemporalAdjusters.firstDayOfMonth()).toString()},
                        new String[]{"lastDayOfMonth()", d.with(TemporalAdjusters.lastDayOfMonth()).toString()},
                        new String[]{"firstDayOfNextMonth()", d.with(TemporalAdjusters.firstDayOfNextMonth()).toString()},
                        new String[]{"firstDayOfYear()", d.with(TemporalAdjusters.firstDayOfYear()).toString()},
                        new String[]{"lastDayOfYear()", d.with(TemporalAdjusters.lastDayOfYear()).toString()},
                        new String[]{"next(FRIDAY)", d.with(TemporalAdjusters.next(DayOfWeek.FRIDAY)).toString()},
                        new String[]{"nextOrSame(SUNDAY)", d.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toString()},
                        new String[]{"previous(MONDAY)", d.with(TemporalAdjusters.previous(DayOfWeek.MONDAY)).toString()},
                        new String[]{"previousOrSame(SUNDAY)", d.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toString()},
                        new String[]{"firstInMonth(MONDAY)", d.with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY)).toString()},
                        new String[]{"lastInMonth(FRIDAY)", d.with(TemporalAdjusters.lastInMonth(DayOfWeek.FRIDAY)).toString()},
                        new String[]{"dayOfWeekInMonth(2, TUESDAY)", d.with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.TUESDAY)).toString()}
                ));

        Console.note(
                "next/previous 是“严格”的下一个/上一个，nextOrSame/previousOrSame 允许就是当天。",
                "firstInMonth/lastInMonth 是“本月第一个/最后一个某星期几”，做排班、结算日常用。");

        Check.eq("本月最后一天", LocalDate.of(2024, 3, 31), d.with(TemporalAdjusters.lastDayOfMonth()));
        Check.eq("下一个周五", LocalDate.of(2024, 4, 5), d.with(TemporalAdjusters.next(DayOfWeek.FRIDAY)));
        Check.eq("本月最后一个周五", LocalDate.of(2024, 3, 29), d.with(TemporalAdjusters.lastInMonth(DayOfWeek.FRIDAY)));
        Check.eq("本月第二个周二", LocalDate.of(2024, 3, 12), d.with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.TUESDAY)));
    }

    private static void customAdjuster() {
        Console.section("10.5 自定义调节器：下一个工作日");

        TemporalAdjuster nextWorkday = TemporalAdjusters.ofDateAdjuster(date -> {
            LocalDate result = date.plusDays(1);
            while (result.getDayOfWeek() == DayOfWeek.SATURDAY || result.getDayOfWeek() == DayOfWeek.SUNDAY) {
                result = result.plusDays(1);
            }
            return result;
        });

        LocalDate friday = LocalDate.of(2024, 3, 29);
        Console.out("起点（周五）", friday);
        Console.out("nextWorkday", friday.with(nextWorkday));
        Console.out("再下一个", friday.with(nextWorkday).with(nextWorkday));

        // 也可以用 lambda 直接写：TemporalAdjuster 是函数式接口
        TemporalAdjuster firstOfQuarter = TemporalAdjusters.ofDateAdjuster(date ->
                date.withMonth(((date.getMonthValue() - 1) / 3) * 3 + 1).withDayOfMonth(1));
        Console.out("本季度第一天", LocalDate.of(2024, 5, 17).with(firstOfQuarter));

        Console.note(
                "TemporalAdjuster 只有一个方法 adjustInto(Temporal)，是函数式接口，",
                "所以 ofDateAdjuster(...) + lambda 就能写出任意“日期规则”。");

        Check.eq("周五的下一个工作日是周一", LocalDate.of(2024, 4, 1), friday.with(nextWorkday));
        Check.eq("5 月属于 Q2，第一天 4-01", LocalDate.of(2024, 4, 1),
                LocalDate.of(2024, 5, 17).with(firstOfQuarter));
    }

    private static void queries() {
        Console.section("10.6 TemporalQueries：从任意时间对象里“问”出信息");

        TemporalAccessor parsed = DateTimeFormatter.ISO_ZONED_DATE_TIME
                .parse("2024-03-31T12:00:00+08:00[Asia/Shanghai]");

        Console.out("zone()", parsed.query(TemporalQueries.zone()));
        Console.out("offset()", parsed.query(TemporalQueries.offset()));
        Console.out("localDate()", parsed.query(TemporalQueries.localDate()));
        Console.out("localTime()", parsed.query(TemporalQueries.localTime()));
        Console.out("precision()（解析结果不记录精度）", parsed.query(TemporalQueries.precision()));
        Console.out("LocalDateTime 的 precision", LocalDateTime.now().query(TemporalQueries.precision()));
        Console.out("LocalDate 的 precision", LocalDate.now().query(TemporalQueries.precision()));
        Console.out("chronology()", parsed.query(TemporalQueries.chronology()));

        Console.note(
                "query() 是“安全提问”：问不到就返回 null，不会抛异常。",
                "上面 precision() 为 null 就是因为“解析出来的字段集合”并没有携带精度信息，",
                "而真正的 LocalDateTime 对象会回答 Nanos、LocalDate 会回答 Days。",
                "写通用工具方法时（比如同时接受 LocalDate 和 ZonedDateTime），query 很有用。");

        Check.eq("解析出时区", ZoneId.of("Asia/Shanghai"), parsed.query(TemporalQueries.zone()));
        Check.eq("解析出日期", LocalDate.of(2024, 3, 31), parsed.query(TemporalQueries.localDate()));
        Check.eq("LocalDate 的精度是天", ChronoUnit.DAYS, LocalDate.now().query(TemporalQueries.precision()));
        Check.eq("LocalDateTime 的精度是纳秒", ChronoUnit.NANOS,
                LocalDateTime.now().query(TemporalQueries.precision()));
    }

    private static void weekFields() {
        Console.section("10.7 WeekFields：一年中的第几周，必须说清“按谁的规矩”");

        LocalDate newYear = LocalDate.of(2021, 1, 1); // 周五
        WeekFields iso = WeekFields.ISO;
        WeekFields us = WeekFields.of(Locale.US);
        WeekFields china = WeekFields.of(Locale.CHINA);

        Console.out("日期", newYear + " (" + newYear.getDayOfWeek() + ")");
        Console.table(
                new String[]{"规则", "周起始日", "第一周最少天数", "weekBasedYear", "weekOfWeekBasedYear"},
                List.of(
                        new String[]{"ISO-8601", String.valueOf(iso.getFirstDayOfWeek()),
                                String.valueOf(iso.getMinimalDaysInFirstWeek()),
                                String.valueOf(newYear.get(iso.weekBasedYear())),
                                String.valueOf(newYear.get(iso.weekOfWeekBasedYear()))},
                        new String[]{"Locale.US", String.valueOf(us.getFirstDayOfWeek()),
                                String.valueOf(us.getMinimalDaysInFirstWeek()),
                                String.valueOf(newYear.get(us.weekBasedYear())),
                                String.valueOf(newYear.get(us.weekOfWeekBasedYear()))},
                        new String[]{"Locale.CHINA", String.valueOf(china.getFirstDayOfWeek()),
                                String.valueOf(china.getMinimalDaysInFirstWeek()),
                                String.valueOf(newYear.get(china.weekBasedYear())),
                                String.valueOf(newYear.get(china.weekOfWeekBasedYear()))}
                ));

        Console.note(
                "ISO-8601：周一为一周之首、第一周至少 4 天 → 2021-01-01 属于 2020-W53；",
                "美国规则：周日为首、1 天即算第一周 → 2021-01-01 属于 2021-W01。",
                "同一个日期，“第几周”可以差一年。跨系统对账时这是真实事故来源。");

        Check.eq("ISO 周历年是 2020", 2020, newYear.get(iso.weekBasedYear()));
        Check.eq("ISO 第 53 周", 53, newYear.get(iso.weekOfWeekBasedYear()));
        Check.eq("美国规则是 2021 年第 1 周", 1, newYear.get(us.weekOfWeekBasedYear()));
    }

    private static void isoFields() {
        Console.section("10.8 IsoFields：季度与 ISO 周字段");

        LocalDate d = LocalDate.of(2024, 5, 17);
        Console.out("日期", d);
        Console.out("QUARTER_OF_YEAR", d.get(IsoFields.QUARTER_OF_YEAR));
        Console.out("DAY_OF_QUARTER", d.get(IsoFields.DAY_OF_QUARTER));
        Console.out("WEEK_OF_WEEK_BASED_YEAR", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        Console.out("WEEK_BASED_YEAR", d.get(IsoFields.WEEK_BASED_YEAR));
        Console.out("with(QUARTER_OF_YEAR, 3)", d.with(IsoFields.QUARTER_OF_YEAR, 3));
        Console.out("plus(1, QUARTER_YEARS)", d.plus(1, IsoFields.QUARTER_YEARS));
        Console.out("2021-01-01 的 WEEK_BASED_YEAR", LocalDate.of(2021, 1, 1).get(IsoFields.WEEK_BASED_YEAR));

        Console.note(
                "IsoFields 提供 ISO-8601 的季度和周字段，是 WeekFields.ISO 的“具名版本”。",
                "做季度报表、按周结算时，它比手写 (month-1)/3+1 更可靠（也更好读）。");

        Check.eq("5 月属于第 2 季度", 2, d.get(IsoFields.QUARTER_OF_YEAR));
        Check.eq("加一个季度到第 3 季度", 3, d.plus(1, IsoFields.QUARTER_YEARS).get(IsoFields.QUARTER_OF_YEAR));
        Check.eq("2021-01-01 的 ISO 周历年是 2020", 2020,
                LocalDate.of(2021, 1, 1).get(IsoFields.WEEK_BASED_YEAR));
    }

    private static void julianFields() {
        Console.section("10.9 JulianFields：天文/科研领域的日数");

        LocalDate d = LocalDate.of(2024, 3, 31);
        Console.out("JULIAN_DAY", d.getLong(JulianFields.JULIAN_DAY));
        Console.out("MODIFIED_JULIAN_DAY", d.getLong(JulianFields.MODIFIED_JULIAN_DAY));
        Console.out("RATA_DIE", d.getLong(JulianFields.RATA_DIE));
        Console.out("EPOCH_DAY", d.toEpochDay());

        Console.note(
                "这三个字段都是从 EPOCH_DAY 平移常数得到的：",
                "MODIFIED_JULIAN_DAY = EPOCH_DAY + 40587，RATA_DIE = EPOCH_DAY + 719163。",
                "天文、卫星、部分科研数据格式用它，日常业务基本用不到。");

        Check.eq("MJD 偏移 40587", 40587L, d.getLong(JulianFields.MODIFIED_JULIAN_DAY) - d.toEpochDay());
        Check.eq("Rata Die 偏移 719163", 719163L, d.getLong(JulianFields.RATA_DIE) - d.toEpochDay());
    }

    private static void support() {
        Console.section("10.10 支持性检查：别对 Instant 问“几号”");

        Instant instant = Instant.now();
        LocalDate date = LocalDate.now();
        ZonedDateTime zoned = ZonedDateTime.now();

        Console.table(
                new String[]{"对象", "支持 MONTHS", "支持 HOURS", "支持 DAY_OF_MONTH"},
                List.of(
                        new String[]{"Instant", String.valueOf(instant.isSupported(ChronoUnit.MONTHS)),
                                String.valueOf(instant.isSupported(ChronoUnit.HOURS)),
                                String.valueOf(instant.isSupported(ChronoField.DAY_OF_MONTH))},
                        new String[]{"LocalDate", String.valueOf(date.isSupported(ChronoUnit.MONTHS)),
                                String.valueOf(date.isSupported(ChronoUnit.HOURS)),
                                String.valueOf(date.isSupported(ChronoField.DAY_OF_MONTH))},
                        new String[]{"ZonedDateTime", String.valueOf(zoned.isSupported(ChronoUnit.MONTHS)),
                                String.valueOf(zoned.isSupported(ChronoUnit.HOURS)),
                                String.valueOf(zoned.isSupported(ChronoField.DAY_OF_MONTH))}
                ));

        Console.note(
                "支持的组合是类型能力决定的，不是运行时状态。",
                "写通用方法前先 isSupported() 探测，比 try/catch 更清晰。");

        Check.isFalse("Instant 不支持月", instant.isSupported(ChronoUnit.MONTHS));
        Check.isFalse("LocalDate 不支持小时", date.isSupported(ChronoUnit.HOURS));
        Check.isTrue("ZonedDateTime 两者都支持",
                zoned.isSupported(ChronoUnit.MONTHS) && zoned.isSupported(ChronoUnit.HOURS));

        Console.blank();
        Console.point("这一层的价值：所有 java.time 类型都实现 Temporal/TemporalAccessor，");
        Console.point("所以可以写出一套通用代码，同时处理日期、时间、带时区的时间。");
        Console.code("static <T extends Temporal> T plusOneMonth(T t) { return (T) t.plus(1, MONTHS); }");

        Check.eq("通用写法对 LocalDate 有效", LocalDate.of(2024, 4, 30),
                LocalDate.of(2024, 3, 31).plus(1, ChronoUnit.MONTHS));
        Check.eq("对 LocalDateTime 也有效", LocalDateTime.of(2024, 4, 30, 12, 0),
                LocalDateTime.of(2024, 3, 31, 12, 0).plus(1, ChronoUnit.MONTHS));
    }
}
