package com.learn.datetime.ch13_convert;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;

/**
 * 第 13 章 转换矩阵：一次把所有互转都写清楚。
 *
 * <p>这是最实用的一章：真实项目里 80% 的日期 bug 都发生在“类型转换”这一层。
 * 记住一句话：<b>任何涉及“时刻”的转换，都必须显式给时区</b>。
 */
public final class Ch13Convert {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final Instant INSTANT = Instant.parse("2024-03-31T04:00:00Z");
    private static final LocalDate DATE = LocalDate.of(2024, 3, 31);
    private static final LocalDateTime DATE_TIME = LocalDateTime.of(2024, 3, 31, 12, 0);

    private Ch13Convert() {
    }

    public static void run() {
        Console.chapter(13, "转换矩阵 —— 新旧类型、数据库、字符串之间怎么互转");

        matrix();
        dateAndInstant();
        dateAndLocal();
        sqlTypes();
        epoch();
        calendar();
        strings();
        whyZone();
        summary();
    }

    private static void matrix() {
        Console.section("13.1 转换矩阵：照着抄就行");

        Console.table(
                new String[]{"从", "到", "代码"},
                List.of(
                        new String[]{"Date", "Instant", "date.toInstant()"},
                        new String[]{"Instant", "Date", "Date.from(instant)"},
                        new String[]{"Date", "LocalDateTime", "LocalDateTime.ofInstant(date.toInstant(), zone)"},
                        new String[]{"LocalDateTime", "Date", "Date.from(ldt.atZone(zone).toInstant())"},
                        new String[]{"Date", "LocalDate", "date.toInstant().atZone(zone).toLocalDate()"},
                        new String[]{"LocalDate", "Date", "Date.from(ld.atStartOfDay(zone).toInstant())"},
                        new String[]{"Instant", "ZonedDateTime", "instant.atZone(zone)"},
                        new String[]{"ZonedDateTime", "Instant", "zdt.toInstant()"},
                        new String[]{"Instant", "LocalDateTime", "LocalDateTime.ofInstant(i, zone)"},
                        new String[]{"LocalDateTime", "Instant", "ldt.atZone(zone).toInstant()"},
                        new String[]{"LocalDateTime", "ZonedDateTime", "ldt.atZone(zone)"},
                        new String[]{"LocalDate", "LocalDateTime", "ld.atStartOfDay() / ld.atTime(t)"},
                        new String[]{"long 毫秒", "LocalDate", "Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()"},
                        new String[]{"LocalDate", "long 毫秒", "ld.atStartOfDay(zone).toInstant().toEpochMilli()"},
                        new String[]{"LocalDate", "epochDay", "ld.toEpochDay() / LocalDate.ofEpochDay(n)"},
                        new String[]{"java.sql.Date", "LocalDate", "sqlDate.toLocalDate()"},
                        new String[]{"LocalDate", "java.sql.Date", "java.sql.Date.valueOf(ld)"},
                        new String[]{"Timestamp", "LocalDateTime", "ts.toLocalDateTime()"},
                        new String[]{"LocalDateTime", "Timestamp", "Timestamp.valueOf(ldt)"},
                        new String[]{"Timestamp", "Instant", "ts.toInstant()"},
                        new String[]{"Instant", "Timestamp", "Timestamp.from(instant)"},
                        new String[]{"Calendar", "ZonedDateTime", "((GregorianCalendar) cal).toZonedDateTime()"},
                        new String[]{"ZonedDateTime", "Calendar", "GregorianCalendar.from(zdt)"},
                        new String[]{"String", "Instant", "Instant.parse(text)"},
                        new String[]{"Instant", "String", "DateTimeFormatter.ISO_INSTANT.format(i)"}
                ));
    }

    private static void dateAndInstant() {
        Console.section("13.2 Date <-> Instant：最核心的一座桥");

        Date date = Date.from(INSTANT);
        Instant back = date.toInstant();

        Console.out("Instant", INSTANT);
        Console.out("Date.from(instant)", date);
        Console.out("date.toInstant()", back);

        Console.note(
                "Date 和 Instant 都是“时间轴上的点”，所以这两步转换是无损的（毫秒精度内）。",
                "上面 Date 打印成 15:00，是因为 toString() 用了 JVM 默认时区（本例是悉尼）—— ",
                "对象本身并没有变，Instant 才是真相。");

        Check.eq("Instant -> Date -> Instant", INSTANT, back);
        Check.eq("毫秒一致", INSTANT.toEpochMilli(), date.getTime());
    }

    private static void dateAndLocal() {
        Console.section("13.3 Date <-> LocalDateTime / LocalDate");

        Date date = Date.from(INSTANT);
        LocalDateTime ldt = LocalDateTime.ofInstant(date.toInstant(), SHANGHAI);
        LocalDate ld = ldt.toLocalDate();

        Console.out("时间点", INSTANT);
        Console.out("-> 上海 LocalDateTime", ldt);
        Console.out("-> 上海 LocalDate", ld);
        Console.out("-> 悉尼 LocalDateTime", LocalDateTime.ofInstant(date.toInstant(), ZoneId.of("Australia/Sydney")));
        Console.out("-> UTC LocalDateTime", LocalDateTime.ofInstant(date.toInstant(), ZoneOffset.UTC));

        Console.out("反向：ldt.atZone(上海).toInstant()", ldt.atZone(SHANGHAI).toInstant());
        Console.out("反向：ld.atStartOfDay(上海).toInstant()", ld.atStartOfDay(SHANGHAI).toInstant());
        Console.out("反向：ld.atTime(9,30).atZone(上海)", ld.atTime(9, 30).atZone(SHANGHAI));

        Console.note(
                "注意：同一个 Date 转成不同时区的 LocalDateTime，结果是不同的。",
                "所以“Date -> LocalDateTime”这一步必须自己决定用哪个时区，API 不会替你猜。");

        Check.eq("Date -> 上海 LocalDateTime", LocalDateTime.of(2024, 3, 31, 12, 0), ldt);
        Check.eq("Date -> UTC LocalDateTime", LocalDateTime.of(2024, 3, 31, 4, 0),
                LocalDateTime.ofInstant(date.toInstant(), ZoneOffset.UTC));
        Check.eq("LocalDate -> Date 往返", ld, date.toInstant().atZone(SHANGHAI).toLocalDate());
    }

    private static void sqlTypes() {
        Console.section("13.4 java.sql.* <-> java.time");

        java.sql.Date sqlDate = java.sql.Date.valueOf(DATE);
        java.sql.Timestamp ts = java.sql.Timestamp.from(INSTANT);
        java.sql.Timestamp tsFromLocal = java.sql.Timestamp.valueOf(DATE_TIME);
        java.sql.Time sqlTime = java.sql.Time.valueOf(LocalTime.of(12, 0));

        Console.out("java.sql.Date.valueOf(2024-03-31)", sqlDate);
        Console.out("  .toLocalDate()", sqlDate.toLocalDate());
        Console.out("Timestamp.from(instant)", ts);
        Console.out("  .toInstant()", ts.toInstant());
        Console.out("Timestamp.valueOf(2024-03-31T12:00)", tsFromLocal);
        Console.out("  .toLocalDateTime()", tsFromLocal.toLocalDateTime());
        Console.out("java.sql.Time.valueOf(12:00)", sqlTime);
        Console.out("  .toLocalTime()", sqlTime.toLocalTime());

        Console.warn("java.sql.Date / Time 的 toInstant() 会抛异常，别想着走 Instant 这条路。");

        Check.eq("sql.Date 往返", DATE, sqlDate.toLocalDate());
        Check.eq("Timestamp.valueOf 往返", DATE_TIME, tsFromLocal.toLocalDateTime());
        Check.eq("Timestamp.from 往返", INSTANT, ts.toInstant());
        Check.eq("sql.Time 往返", LocalTime.of(12, 0), sqlTime.toLocalTime());
    }

    private static void epoch() {
        Console.section("13.5 epoch 毫秒 / epoch 天");

        long millis = INSTANT.toEpochMilli();
        Instant fromMillis = Instant.ofEpochMilli(millis);
        LocalDate fromMillisDate = fromMillis.atZone(SHANGHAI).toLocalDate();

        Console.out("instant.toEpochMilli()", millis);
        Console.out("Instant.ofEpochMilli(ms)", fromMillis);
        Console.out("毫秒 -> 上海日期", fromMillisDate);
        Console.out("LocalDate.toEpochDay()", DATE.toEpochDay());
        Console.out("LocalDate.ofEpochDay(19813)", LocalDate.ofEpochDay(19813));
        Console.out("DATE.atStartOfDay(上海).toEpochMilli()", DATE.atStartOfDay(SHANGHAI).toInstant().toEpochMilli());

        Console.note(
                "epoch 天是“从 1970-01-01 起的天数”，跟时区无关，非常适合存“生日、账单日”。",
                "epoch 毫秒是“时刻”，跟时区无关，非常适合存“发生时间”。");

        Check.eq("毫秒往返", INSTANT, fromMillis);
        Check.eq("epoch 天往返", DATE, LocalDate.ofEpochDay(DATE.toEpochDay()));
        Check.eq("19813 = 2024-03-31", LocalDate.of(2024, 3, 31), LocalDate.ofEpochDay(19813));
    }

    private static void calendar() {
        Console.section("13.6 Calendar <-> 新 API");

        ZonedDateTime zdt = INSTANT.atZone(SHANGHAI);
        GregorianCalendar cal = GregorianCalendar.from(zdt);

        Console.out("GregorianCalendar.from(zdt)", cal.toInstant() + " / " + cal.getTimeZone().getID());
        Console.out("cal.toZonedDateTime()", cal.toZonedDateTime());
        Console.out("cal.toInstant()", cal.toInstant());
        Console.out("cal.getTime()（Date）", cal.getTime());

        Calendar plain = Calendar.getInstance();
        plain.setTimeInMillis(INSTANT.toEpochMilli());
        Console.out("Calendar.setTimeInMillis + getTime", plain.getTime().toInstant());

        Console.note(
                "GregorianCalendar.from(ZonedDateTime) 会保留时区；",
                "普通的 Calendar 只认时区 ID，没有夏令时规则对象。");

        Check.eq("zdt -> Calendar -> zdt", zdt, cal.toZonedDateTime());
    }

    private static void strings() {
        Console.section("13.7 字符串 <-> 时间对象");

        Console.out("ISO_INSTANT.format", DateTimeFormatter.ISO_INSTANT.format(INSTANT));
        Console.out("Instant.parse", Instant.parse("2024-03-31T04:00:00Z"));
        Console.out("ISO_LOCAL_DATE.format", DateTimeFormatter.ISO_LOCAL_DATE.format(DATE));
        Console.out("LocalDate.parse", LocalDate.parse("2024-03-31"));
        Console.out("ISO_LOCAL_DATE_TIME.format", DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(DATE_TIME));
        Console.out("LocalDateTime.parse", LocalDateTime.parse("2024-03-31T12:00:00"));
        Console.out("ISO_ZONED_DATE_TIME.format", DateTimeFormatter.ISO_ZONED_DATE_TIME.format(INSTANT.atZone(SHANGHAI)));
        Console.out("ZonedDateTime.parse", ZonedDateTime.parse("2024-03-31T12:00:00+08:00[Asia/Shanghai]"));
        Console.out("RFC_1123", DateTimeFormatter.RFC_1123_DATE_TIME.format(INSTANT.atZone(ZoneOffset.UTC)));

        Console.note(
                "parse 用的 formatter 必须和 format 的一致，否则会抛 DateTimeParseException。",
                "接口传输建议用 ISO_INSTANT 或 ISO_OFFSET_DATE_TIME。");

        String text = DateTimeFormatter.ISO_INSTANT.format(INSTANT);
        Check.eq("字符串往返", INSTANT, Instant.parse(text));
        Check.eq("ZonedDateTime 字符串往返", INSTANT.atZone(SHANGHAI),
                ZonedDateTime.parse(DateTimeFormatter.ISO_ZONED_DATE_TIME.format(INSTANT.atZone(SHANGHAI))));
    }

    private static void whyZone() {
        Console.section("13.8 为什么每次转换都要时区：同一钟面，不同时刻");

        LocalDateTime noon = LocalDateTime.of(2024, 3, 31, 12, 0);
        Instant inShanghai = noon.atZone(SHANGHAI).toInstant();
        Instant inSydney = noon.atZone(ZoneId.of("Australia/Sydney")).toInstant();

        Console.out("2024-03-31 12:00 在上海", inShanghai);
        Console.out("2024-03-31 12:00 在悉尼", inSydney);
        Console.out("相差", java.time.Duration.between(inSydney, inShanghai).toHours() + " 小时");

        Console.warn("LocalDateTime 单独存下来，就丢掉“这是哪个时区的 12:00”这个关键信息。");
        Console.point("存“时刻”用 Instant；存“用户本地的钟面”则必须额外存一个 ZoneId。");

        Check.eq("同一钟面差 3 小时", 3L, java.time.Duration.between(inSydney, inShanghai).toHours());
        Check.isFalse("两个瞬间不相等", inShanghai.equals(inSydney));
    }

    private static void summary() {
        Console.blank();
        Console.point("Date <-> Instant 无损；其它转换都要显式时区。");
        Console.point("java.sql.* 只在 JDBC 边界出现，进业务层立刻换成 java.time。");
        Console.point("epoch 毫秒存时刻，epoch 天存日历日期，两者都不带时区。");
        Console.point("拿不准时，问自己一句：我要的是“何时”还是“哪天”？");
    }
}
