package com.learn.datetime.ch08_partial;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.time.Year;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * 第 8 章 Year / YearMonth / MonthDay / DayOfWeek / Month：只有“一部分”的日期。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道这些“部分日期”类型各自的用途（账单月、周年日、每周几）；</li>
 *   <li>会用 isValidYear 判断“2 月 29 日”这种日期在目标年是否成立；</li>
 *   <li>彻底记住新旧 API 的月份/星期索引差异（有一张对照表）；</li>
 *   <li>会用 DayOfWeek/Month 枚举做业务判断，而不是比较魔法数字。</li>
 * </ol>
 */
public final class Ch08Partial {

    private Ch08Partial() {
    }

    public static void run() {
        Console.chapter(8, "Year / YearMonth / MonthDay / DayOfWeek / Month —— 部分日期类型");

        year();
        yearMonth();
        monthDay();
        dayOfWeek();
        monthEnum();
        indexTable();
        combine();
        summary();
    }

    private static void year() {
        Console.section("8.1 Year：只关心年份");

        Year y = Year.of(2024);
        Console.out("Year.of(2024)", y);
        Console.out("isLeap()", y.isLeap());
        Console.out("length()", y.length());
        Console.out("atDay(91)", y.atDay(91));
        Console.out("atMonth(3)", y.atMonth(3));
        Console.out("atMonth(Month.MARCH)", y.atMonth(Month.MARCH));
        Console.out("atMonthDay(MonthDay.of(2, 29))", y.atMonthDay(MonthDay.of(2, 29)));
        Console.out("plusYears(1)", y.plusYears(1));
        Console.out("Year.now()", Year.now());
        Console.out("Year.parse(\"2024\")", Year.parse("2024"));

        Console.note(
                "Year 适合保存“年份”这种粗粒度信息，比如统计口径、车型年款。",
                "isLeap() 用的是格里高利历闰年规则：能被 4 整除，但整百年必须能被 400 整除。");

        Check.isTrue("2024 是闰年", Year.of(2024).isLeap());
        Check.isFalse("1900 不是闰年", Year.of(1900).isLeap());
        Check.isTrue("2000 是闰年", Year.of(2000).isLeap());
        Check.eq("闰年 366 天", 366, Year.of(2024).length());
        Check.eq("第 91 天是 3 月 31 日", LocalDate.of(2024, 3, 31), y.atDay(91));
    }

    private static void yearMonth() {
        Console.section("8.2 YearMonth：账单月、工资月最爱它");

        YearMonth ym = YearMonth.of(2024, 2);
        Console.out("YearMonth.of(2024, 2)", ym);
        Console.out("lengthOfMonth()", ym.lengthOfMonth());
        Console.out("isLeapYear()", ym.isLeapYear());
        Console.out("atDay(29)", ym.atDay(29));
        Console.out("atEndOfMonth()", ym.atEndOfMonth());
        Console.out("plusMonths(1)", ym.plusMonths(1));
        Console.out("minusMonths(1)", ym.minusMonths(1));
        Console.out("YearMonth.parse(\"2024-02\")", YearMonth.parse("2024-02"));
        Console.out("atEndOfMonth() 的月末自动跟随", YearMonth.of(2024, 4).atEndOfMonth());

        Console.out("ChronoUnit.MONTHS.between(2023-01, 2024-03)",
                ChronoUnit.MONTHS.between(YearMonth.of(2023, 1), YearMonth.of(2024, 3)));

        Console.note(
                "YearMonth 天然解决“这个月有几天”—— 不用再写 Calendar.getActualMaximum。",
                "计费、账期、报表月度区间，优先用它而不是字符串或两个 LocalDate。");

        Check.eq("2024-02 有 29 天", 29, ym.lengthOfMonth());
        Check.eq("月末", LocalDate.of(2024, 2, 29), ym.atEndOfMonth());
        Check.eq("相隔 14 个月", 14L, ChronoUnit.MONTHS.between(YearMonth.of(2023, 1), YearMonth.of(2024, 3)));
    }

    private static void monthDay() {
        Console.section("8.3 MonthDay：周年日、生日、节日");

        MonthDay md = MonthDay.of(2, 29);
        Console.out("MonthDay.of(2, 29)", md);
        Console.out("isValidYear(2024)", md.isValidYear(2024));
        Console.out("isValidYear(2023)", md.isValidYear(2023));
        Console.out("atYear(2024)", md.atYear(2024));
        Console.out("atYear(2023)（平年会钳制）", md.atYear(2023));

        Console.out("MonthDay.parse(\"--02-29\")", MonthDay.parse("--02-29"));
        Console.out("MonthDay.now()", MonthDay.now());

        Console.note(
                "atYear(2023) 不会抛异常，而是把 2-29 钳制到 2-28。",
                "做“生日提醒”时要先 isValidYear() 判断，再决定是 2-28 还是 3-1 庆祝。");

        Check.isTrue("闰年合法", md.isValidYear(2024));
        Check.isFalse("平年不合法", md.isValidYear(2023));
        Check.eq("平年钳制到 2-28", LocalDate.of(2023, 2, 28), md.atYear(2023));
    }

    private static void dayOfWeek() {
        Console.section("8.4 DayOfWeek：枚举比数字安全得多");

        Console.out("DayOfWeek.MONDAY.getValue()", DayOfWeek.MONDAY.getValue());
        Console.out("DayOfWeek.SUNDAY.getValue()", DayOfWeek.SUNDAY.getValue());
        Console.out("DayOfWeek.of(7)", DayOfWeek.of(7));
        Console.out("DayOfWeek.of(1)", DayOfWeek.of(1));
        Console.out("SUNDAY.plus(1)", DayOfWeek.SUNDAY.plus(1));
        Console.out("MONDAY.minus(1)", DayOfWeek.MONDAY.minus(1));
        Console.out("中文全称", DayOfWeek.MONDAY.getDisplayName(TextStyle.FULL, Locale.CHINA));
        Console.out("英文简称", DayOfWeek.MONDAY.getDisplayName(TextStyle.SHORT, Locale.US));

        LocalDate sunday = LocalDate.of(2024, 3, 31);
        Console.out("2024-03-31 的星期", DayOfWeek.from(sunday));
        Console.out("with(DayOfWeek.MONDAY)", sunday.with(DayOfWeek.MONDAY));
        Console.out("with(TemporalAdjusters.next(MONDAY))",
                sunday.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY)));

        Console.note(
                "with(DayOfWeek.MONDAY) 是把日期调整到“同一周的周一”（可能往前跳）；",
                "next(MONDAY) 是“下一个周一”（一定往后跳）。两者差一周，别混用。");

        Check.thrown("DayOfWeek.of(8) 越界", DateTimeException.class, () -> DayOfWeek.of(8));
        Check.eq("周日 +1 = 周一", DayOfWeek.MONDAY, DayOfWeek.SUNDAY.plus(1));
        Check.eq("同一周的周一", LocalDate.of(2024, 3, 25), sunday.with(DayOfWeek.MONDAY));
        Check.eq("下一个周一", LocalDate.of(2024, 4, 1),
                sunday.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY)));
    }

    private static void monthEnum() {
        Console.section("8.5 Month：1 基的月份枚举");

        Console.out("Month.MARCH.getValue()", Month.MARCH.getValue());
        Console.out("Month.of(3)", Month.of(3));
        Console.out("MARCH.plus(1)", Month.MARCH.plus(1));
        Console.out("FEBRUARY.minLength() / maxLength()", Month.FEBRUARY.minLength() + " / " + Month.FEBRUARY.maxLength());
        Console.out("MARCH.firstDayOfYear(false)", Month.MARCH.firstDayOfYear(false));
        Console.out("MARCH.firstDayOfYear(true)", Month.MARCH.firstDayOfYear(true));
        Console.out("中文全称", Month.MARCH.getDisplayName(TextStyle.FULL, Locale.CHINA));
        Console.out("英文简称", Month.MARCH.getDisplayName(TextStyle.SHORT, Locale.US));
        Console.out("LocalDate.of(2024, 1, 31).with(Month.FEBRUARY)",
                LocalDate.of(2024, 1, 31).with(Month.FEBRUARY));

        Console.note(
                "firstDayOfYear 返回“这个月 1 号是当年的第几天”，闰年参数会改变结果。",
                "这是一行代码算“季度起始日”的基础。");

        Check.thrown("Month.of(13) 越界", DateTimeException.class, () -> Month.of(13));
        Check.eq("3 月 1 日是平年第 60 天", 60, Month.MARCH.firstDayOfYear(false));
        Check.eq("3 月 1 日是闰年第 61 天", 61, Month.MARCH.firstDayOfYear(true));
        Check.eq("2 月最大 29 天", 29, Month.FEBRUARY.maxLength());
        Check.eq("with(Month.FEBRUARY) 会钳制", LocalDate.of(2024, 2, 29),
                LocalDate.of(2024, 1, 31).with(Month.FEBRUARY));
    }

    private static void indexTable() {
        Console.section("8.6 索引对照表：这张表能救你无数次");

        Console.table(
                new String[]{"概念", "java.util.Calendar", "java.time"},
                List.of(
                        new String[]{"月份起点", "0（JANUARY=0）", "1（JANUARY=1）"},
                        new String[]{"12 月", "Calendar.DECEMBER = 11", "Month.DECEMBER = 12"},
                        new String[]{"星期起点", "1 = 周日", "1 = 周一"},
                        new String[]{"周六", "7", "6"},
                        new String[]{"周日", "1", "7"},
                        new String[]{"年份", "正常", "正常"},
                        new String[]{"获取月份", "get(Calendar.MONTH) 返回 int", "getMonth() 返回 Month 枚举"}
                ));

        Console.note(
                "为什么 Calendar 的周日是 1？因为它是 1970 年代跟着 C 的 tm 结构设计的。",
                "java.time 改用 ISO-8601 惯例：周一是一周的第一天。");

        Console.out("同一时刻两种表示（2024-03-31 周日）",
                "Calendar.MONTH+1=" + (Calendar.MARCH + 1)
                        + ", Calendar.DAY_OF_WEEK=" + Calendar.SUNDAY
                        + " | Month=" + LocalDate.of(2024, 3, 31).getMonthValue()
                        + ", DayOfWeek=" + LocalDate.of(2024, 3, 31).getDayOfWeek().getValue());

        Check.eq("Calendar 的 3 月是 2", 2, Calendar.MARCH);
        Check.eq("Month 的 3 月是 3", 3, Month.MARCH.getValue());
        Check.eq("Calendar 的周日是 1", 1, Calendar.SUNDAY);
        Check.eq("DayOfWeek 的周日是 7", 7, DayOfWeek.SUNDAY.getValue());
    }

    private static void combine() {
        Console.section("8.7 组合使用：用部分日期去调整完整日期");

        LocalDate date = LocalDate.of(2024, 1, 31);
        Console.out("起点", date);
        Console.out("with(MonthDay.of(2, 29))", date.with(MonthDay.of(2, 29)));
        Console.out("with(Month.FEBRUARY)", date.with(Month.FEBRUARY));
        Console.out("with(Year.of(2025))", date.with(Year.of(2025)));
        Console.out("with(YearMonth.of(2024, 2))", date.with(YearMonth.of(2024, 2)));
        Console.out("with(DayOfWeek.FRIDAY)", date.with(DayOfWeek.FRIDAY));

        Console.note(
                "所有部分日期类型都实现了 TemporalAdjuster，",
                "所以可以直接 localDate.with(part)，非常方便做“今年生日”“本月账期”这类计算。");

        Check.eq("换成闰年 2-29", LocalDate.of(2024, 2, 29), date.with(MonthDay.of(2, 29)));
        Check.eq("换成 2025 年", LocalDate.of(2025, 1, 31), date.with(Year.of(2025)));
    }

    private static void summary() {
        Console.blank();
        Console.point("Year / YearMonth / MonthDay 是“缺了一部分”的日期，专门解决粗粒度业务。");
        Console.point("MonthDay.atYear 会钳制；判断合法性用 isValidYear。");
        Console.point("月份 1 基、星期 1=周一 —— 和 Calendar 完全相反，务必对照记忆。");
        Console.point("能用枚举就别用 int 常量，编译期就能发现越界和拼写错误。");
    }
}
