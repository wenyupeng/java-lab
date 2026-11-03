package com.learn.datetime.ch02_calendar;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 第 2 章 Calendar / GregorianCalendar：把 long 解释成“年月日时分秒”。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道 Calendar 是“字段容器 + 换算规则”，字段是 0 基/1 基混杂的；</li>
 *   <li>分清 add() 与 roll() 的区别；</li>
 *   <li>理解 lenient 模式为什么会把 2 月 30 日变成 3 月 1 日；</li>
 *   <li>见过 1582 年儒略历/格里高利历切换造成的“消失的 10 天”；</li>
 *   <li>说得出为什么新代码不该再用它。</li>
 * </ol>
 */
public final class Ch02Calendar {

    private static final TimeZone SHANGHAI = TimeZone.getTimeZone("Asia/Shanghai");

    private Ch02Calendar() {
    }

    public static void run() {
        Console.chapter(2, "Calendar / GregorianCalendar —— 字段容器与它的 0 基陷阱");

        fields();
        addVsRoll();
        lenient();
        actualMaximum();
        timeZone();
        gregorianCutover();
        builder();
        limitations();
    }

    /** 造一个干净的、指定日期的日历（清空所有字段，避免带上“现在”的残留值） */
    private static Calendar calendarOf(int year, int month, int day) {
        Calendar c = Calendar.getInstance(SHANGHAI, Locale.CHINA);
        c.clear();
        c.set(year, month, day, 0, 0, 0);
        return c;
    }

    private static String dateText(Calendar c) {
        return String.format("%04d-%02d-%02d %02d:%02d:%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND));
    }

    private static void fields() {
        Console.section("2.1 字段：同一个对象，多种视角");

        Calendar c = calendarOf(2024, Calendar.MARCH, 31);
        c.set(Calendar.HOUR_OF_DAY, 23);
        c.set(Calendar.MINUTE, 59);
        c.set(Calendar.SECOND, 59);

        Console.out("getInstance() 的真实类型", c.getClass().getName());
        Console.out("YEAR", c.get(Calendar.YEAR));
        Console.out("MONTH", c.get(Calendar.MONTH));
        Console.out("DAY_OF_MONTH", c.get(Calendar.DAY_OF_MONTH));
        Console.out("DAY_OF_YEAR", c.get(Calendar.DAY_OF_YEAR));
        Console.out("DAY_OF_WEEK", c.get(Calendar.DAY_OF_WEEK));
        Console.out("HOUR_OF_DAY", c.get(Calendar.HOUR_OF_DAY));
        Console.out("WEEK_OF_YEAR", c.get(Calendar.WEEK_OF_YEAR));
        Console.out("toString", dateText(c));

        Console.table(
                new String[]{"字段", "本行值", "取值范围", "备注"},
                java.util.List.of(
                        new String[]{"MONTH", String.valueOf(c.get(Calendar.MONTH)), "0~11", "0=一月，这是最大的坑"},
                        new String[]{"DAY_OF_MONTH", String.valueOf(c.get(Calendar.DAY_OF_MONTH)), "1~31", "口语里的“几号”"},
                        new String[]{"DAY_OF_WEEK", String.valueOf(c.get(Calendar.DAY_OF_WEEK)), "1~7", "1=周日，7=周六"},
                        new String[]{"DAY_OF_YEAR", String.valueOf(c.get(Calendar.DAY_OF_YEAR)), "1~366", "2024 是闰年"},
                        new String[]{"WEEK_OF_YEAR", String.valueOf(c.get(Calendar.WEEK_OF_YEAR)), "1~53", "依赖 Locale 的周规则"}
                ));

        Console.note(
                "Calendar 内部保存的是字段数组 fields[]，只有在需要时才换算成毫秒。",
                "所以 set() 之后 getTime() 才会真正计算，getTimeInMillis() 才是真相。");

        Check.eq("MONTH 是 0 基", 2, c.get(Calendar.MONTH));
        Check.eq("DAY_OF_WEEK 1 表示周日", Calendar.SUNDAY, c.get(Calendar.DAY_OF_WEEK));
        Check.eq("3 月 31 日是第 91 天", 91, c.get(Calendar.DAY_OF_YEAR));
    }

    private static void addVsRoll() {
        Console.section("2.2 add() 与 roll()：一个会进位，一个只在本字段内绕圈");

        Calendar a = calendarOf(2024, Calendar.JANUARY, 31);
        Console.out("起点", dateText(a));

        a.add(Calendar.DAY_OF_MONTH, 1);
        Console.out("add(DAY_OF_MONTH, 1)", dateText(a));

        Calendar b = calendarOf(2024, Calendar.JANUARY, 31);
        b.roll(Calendar.DAY_OF_MONTH, 1);
        Console.out("roll(DAY_OF_MONTH, 1)", dateText(b));

        Calendar c = calendarOf(2024, Calendar.JANUARY, 31);
        c.add(Calendar.MONTH, 1);
        Console.out("add(MONTH, 1)", dateText(c));

        Calendar d = calendarOf(2024, Calendar.DECEMBER, 15);
        d.roll(Calendar.MONTH, 1);
        Console.out("12 月 roll(MONTH, 1)", dateText(d));

        Console.note(
                "add()：超出范围会向更大的字段进位。1 月 31 日 +1 天 = 2 月 1 日；",
                "       1 月 31 日 +1 月 = 2 月 29 日（被“钳制”到当月最大天数）。",
                "roll()：只在本字段范围内循环，不影响更大字段。",
                "       1 月 31 日 roll(+1 天) = 1 月 1 日；12 月 roll(+1 月) = 1 月，年份仍是 2024。");

        Check.eq("add 会进位到 2 月 1 日", "2024-02-01", dateText(a).substring(0, 10));
        Check.eq("roll 只在月内绕圈到 1 月 1 日", "2024-01-01", dateText(b).substring(0, 10));
        Check.eq("add(MONTH) 钳制到 2 月 29 日", "2024-02-29", dateText(c).substring(0, 10));
        Check.eq("roll(MONTH) 不跨年", "2024-01-15", dateText(d).substring(0, 10));
    }

    private static void lenient() {
        Console.section("2.3 lenient：宽容模式会“帮你”改成合法日期");

        Calendar lenient = calendarOf(2024, Calendar.FEBRUARY, 1);
        lenient.set(2024, Calendar.FEBRUARY, 30); // 2 月没有 30 日
        Console.out("宽容模式 set(2024, 1, 30)", dateText(lenient));

        Console.note(
                "默认 lenient = true，Calendar 会把越界的字段“滚动”成合法值：",
                "2024-02-30 被当成 2024-02-29 的下一天，即 2024-03-01。",
                "这种做法在业务里非常危险 —— 错误输入被静默接受。");

        Check.eq("宽容模式把 2 月 30 日变成 3 月 1 日", "2024-03-01", dateText(lenient).substring(0, 10));

        Calendar strict = calendarOf(2024, Calendar.FEBRUARY, 1);
        strict.setLenient(false);
        strict.set(2024, Calendar.FEBRUARY, 30);
        Check.thrown("严格模式 setLenient(false) 抛异常", IllegalArgumentException.class, strict::getTime);

        Console.code("calendar.setLenient(false);");
        Console.point("只要做输入校验，第一件事就是 setLenient(false)。");
    }

    private static void actualMaximum() {
        Console.section("2.4 当月到底有几天：getActualMaximum");

        Calendar feb2024 = calendarOf(2024, Calendar.FEBRUARY, 1);
        Calendar feb2023 = calendarOf(2023, Calendar.FEBRUARY, 1);

        Console.out("2024-02 getActualMaximum(DAY_OF_MONTH)", feb2024.getActualMaximum(Calendar.DAY_OF_MONTH));
        Console.out("2023-02 getActualMaximum(DAY_OF_MONTH)", feb2023.getActualMaximum(Calendar.DAY_OF_MONTH));
        Console.out("getMaximum(DAY_OF_MONTH)", feb2024.getMaximum(Calendar.DAY_OF_MONTH));
        Console.out("getMinimum(DAY_OF_MONTH)", feb2024.getMinimum(Calendar.DAY_OF_MONTH));

        Console.note(
                "getMaximum 是“这个字段理论上最大”，永远是 31；",
                "getActualMaximum 才是“当前这一月实际最大”，2 月会给出 28/29。",
                "两者混用是统计“本月天数”时的经典 bug。");

        Check.eq("2024 年 2 月有 29 天", 29, feb2024.getActualMaximum(Calendar.DAY_OF_MONTH));
        Check.eq("2023 年 2 月有 28 天", 28, feb2023.getActualMaximum(Calendar.DAY_OF_MONTH));
        Check.eq("getMaximum 恒为 31", 31, feb2024.getMaximum(Calendar.DAY_OF_MONTH));
    }

    private static void timeZone() {
        Console.section("2.5 时区：同一个毫秒，不同的墙上时间");

        long millis = 1711886400000L; // 2024-03-31T12:00:00Z

        for (String id : new String[]{"UTC", "Asia/Shanghai", "America/New_York", "Australia/Sydney"}) {
            Calendar c = Calendar.getInstance(TimeZone.getTimeZone(id), Locale.ROOT);
            c.setTimeInMillis(millis);
            Console.out(id, dateText(c)
                    + "  (offset=" + c.get(Calendar.ZONE_OFFSET) + "ms, dst=" + c.get(Calendar.DST_OFFSET) + "ms)");
        }

        Console.note(
                "ZONE_OFFSET 是标准时差，DST_OFFSET 是夏令时额外偏移；",
                "两者相加才是此刻真正的 UTC 偏移。java.time 里用 ZoneRules 一步搞定。");

        Calendar sh = Calendar.getInstance(SHANGHAI, Locale.CHINA);
        sh.setTimeInMillis(millis);
        Console.out("上海时间", dateText(sh));

        Check.eq("同一毫秒在上海是 20:00", 20, sh.get(Calendar.HOUR_OF_DAY));
    }

    private static void gregorianCutover() {
        Console.section("2.6 1582 年：消失的 10 天");

        GregorianCalendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        c.clear();
        c.set(1582, Calendar.OCTOBER, 4);
        Console.out("格里高利切换日", c.getGregorianChange().toInstant());

        c.add(Calendar.DAY_OF_MONTH, 1);
        Console.out("1582-10-04 加 1 天", dateText(c));

        Console.note(
                "1582-10-04 的次日就是 1582-10-15：中间 10 天在历史上从未存在。",
                "Calendar 默认同时支持儒略历和格里高利历，切换点是 1582-10-15。",
                "现代日期库（java.time）一律使用“前推格里高利历”，不处理这段历史。");

        Check.eq("1582-10-04 +1 天 = 1582-10-15", "1582-10-15", dateText(c).substring(0, 10));

        GregorianCalendar proleptic = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        proleptic.setGregorianChange(new Date(Long.MAX_VALUE)); // 关闭切换，全程用格里高利历
        proleptic.clear();
        proleptic.set(1582, Calendar.OCTOBER, 4);
        proleptic.add(Calendar.DAY_OF_MONTH, 1);
        Console.out("关闭切换后再加 1 天", dateText(proleptic));
        Check.eq("前推格里高利历下就是 10-05", "1582-10-05", dateText(proleptic).substring(0, 10));
    }

    private static void builder() {
        Console.section("2.7 Calendar.Builder：稍微好一点的构造方式");

        Calendar built = new Calendar.Builder()
                .setDate(2024, Calendar.MARCH, 31)
                .setTimeOfDay(8, 30, 0)
                .setTimeZone(SHANGHAI)
                .build();

        Console.out("Builder 构造", dateText(built));
        Console.note("Builder 里的月份仍然是 0 基 —— 换汤不换药。");
        Check.eq("Builder 结果", "2024-03-31 08:30:00", dateText(built));
    }

    private static void limitations() {
        Console.section("2.8 为什么新代码不要再用 Calendar");

        Console.table(
                new String[]{"问题", "说明"},
                java.util.List.of(
                        new String[]{"可变", "set/add 会修改自身，无法安全共享、不能当 Map key"},
                        new String[]{"索引反直觉", "MONTH 从 0 开始，DAY_OF_WEEK 从周日开始"},
                        new String[]{"线程不安全", "SimpleDateFormat 与 Calendar 共享会出错"},
                        new String[]{"lenient 默认开启", "非法日期被静默修正"},
                        new String[]{"API 冗长", "空指针返回、用常量而不是枚举，编译期无检查"},
                        new String[]{"语义混杂", "既表示时间点，又表示日历字段，容易误用"}
                ));

        Console.point("替代品：LocalDate / LocalDateTime / ZonedDateTime（第 6、7 章）。");
        Console.point("只有在维护老代码、或对接只认 Calendar 的旧 API 时才需要它。");
    }
}
