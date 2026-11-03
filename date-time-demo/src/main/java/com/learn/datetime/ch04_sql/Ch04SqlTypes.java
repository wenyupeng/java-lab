package com.learn.datetime.ch04_sql;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Date;
import java.util.List;

/**
 * 第 4 章 java.sql.Date / Time / Timestamp：数据库边界上的三种“假日期”。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道它们都继承自 java.util.Date，但语义被“阉割”过；</li>
 *   <li>知道 java.sql.Date 只有日期、java.sql.Time 只有时间、Timestamp 才有纳秒；</li>
 *   <li>踩到 toInstant() 会抛异常、getTime() 丢纳秒、equals 不对称这三个坑；</li>
 *   <li>记住 JDBC 4.2 之后该怎么映射。</li>
 * </ol>
 */
@SuppressWarnings("deprecation")
public final class Ch04SqlTypes {

    private Ch04SqlTypes() {
    }

    public static void run() {
        Console.chapter(4, "java.sql.* —— 数据库边界上的 Date / Time / Timestamp");

        hierarchy();
        sqlDate();
        sqlTime();
        sqlTimestamp();
        nanosAndEqualsTrap();
        jdbcMapping();
        bestPractice();
    }

    private static void hierarchy() {
        Console.section("4.1 继承关系：它们都是 java.util.Date 的子类");

        java.sql.Date date = java.sql.Date.valueOf(LocalDate.of(2024, 3, 31));
        Time time = Time.valueOf(LocalTime.of(12, 30, 45));
        Timestamp ts = Timestamp.valueOf(LocalDateTime.of(2024, 3, 31, 12, 30, 45));

        Console.out("java.sql.Date 是 Date 吗", date instanceof Date);
        Console.out("java.sql.Time 是 Date 吗", time instanceof Date);
        Console.out("Timestamp 是 Date 吗", ts instanceof Date);

        Console.table(
                new String[]{"类型", "对应 SQL 类型", "精度", "java.time 对应"},
                List.of(
                        new String[]{"java.sql.Date", "DATE", "年-月-日（时间清零）", "LocalDate"},
                        new String[]{"java.sql.Time", "TIME", "时:分:秒（日期为 1970-01-01）", "LocalTime"},
                        new String[]{"java.sql.Timestamp", "TIMESTAMP", "纳秒", "LocalDateTime"},
                        new String[]{"（无）", "TIMESTAMP WITH TIME ZONE", "纳秒 + 偏移", "OffsetDateTime"}
                ));

        Console.note(
                "它们继承 Date 只是历史原因（JDBC 1.0 时 java.time 还不存在）。",
                "继承带来的副作用是：一个 Timestamp 可以被当成 Date 传进任何老方法，",
                "从而在不知不觉中丢掉纳秒、或者被当成“只有日期”处理。");
    }

    private static void sqlDate() {
        Console.section("4.2 java.sql.Date：只有日期，没有时间");

        LocalDate localDate = LocalDate.of(2024, 3, 31);
        java.sql.Date sqlDate = java.sql.Date.valueOf(localDate);

        Console.out("valueOf(2024-03-31)", sqlDate);
        Console.out("toString()", sqlDate.toString());
        Console.out("toLocalDate()", sqlDate.toLocalDate());
        Console.out("getTime()", sqlDate.getTime());
        Console.out("该毫秒值的本地时间",
                Instant.ofEpochMilli(sqlDate.getTime()).atZone(java.time.ZoneId.systemDefault()));

        Console.note(
                "valueOf(LocalDate) 会取“本地时区当天 00:00:00”的毫秒值。",
                "所以它内部其实仍是一个时刻，只是时间部分被归零 —— 换时区就可能变成前一天。");
        Console.warn("java.sql.Date 还禁用了一切时间字段：getHours() 直接抛异常，不是返回 0。");
        Console.warn("java.sql.Date.toInstant() 也不支持，必须显式指定时区。");

        Check.eq("到 LocalDate 无损", localDate, sqlDate.toLocalDate());
        Check.thrown("getHours() 被禁用", IllegalArgumentException.class, sqlDate::getHours);
        Check.thrown("toInstant() 不支持", UnsupportedOperationException.class, sqlDate::toInstant);

        Console.code("Instant i = sqlDate.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant();");
    }

    private static void sqlTime() {
        Console.section("4.3 java.sql.Time：只有时间，日期固定是 1970-01-01");

        Time time = Time.valueOf(LocalTime.of(23, 59, 59));
        Console.out("valueOf(23:59:59)", time);
        Console.out("toLocalTime()", time.toLocalTime());
        Console.out("getTime()", time.getTime());
        Console.warn("getTime() 是 86399000 吗？不一定 —— 它带着本地时区的偏移。");

        Console.note(
                "Time 内部存的是“1970-01-01 那天的这个时刻”的毫秒数。",
                "在东八区，23:59:59 的毫秒值比 UTC 少 8 小时，所以不能拿它做算术。");

        Check.eq("到 LocalTime 无损", LocalTime.of(23, 59, 59), time.toLocalTime());
        Check.thrown("Time.toInstant() 同样不支持", UnsupportedOperationException.class, time::toInstant);
    }

    private static void sqlTimestamp() {
        Console.section("4.4 java.sql.Timestamp：唯一带纳秒的那个");

        LocalDateTime ldt = LocalDateTime.of(2024, 3, 31, 12, 0, 0, 123_456_789);
        Timestamp ts = Timestamp.valueOf(ldt);

        Console.out("valueOf(LocalDateTime)", ts.toLocalDateTime());
        Console.out("getNanos()", ts.getNanos());
        Console.out("getTime()", ts.getTime());
        Console.out("toInstant()", ts.toInstant());
        Console.out("toLocalDateTime()", ts.toLocalDateTime());

        Console.warn("toString()/toLocalDateTime() 用的是 JVM 默认时区，服务器换个时区结果就变。");

        Console.note(
                "getTime() 只有毫秒精度：123456789 纳秒被截成 123 毫秒。",
                "所以 ts.getTime() 和 ts.getNanos() 必须配合使用，或者直接用 toInstant()。");

        Check.eq("纳秒被保留", 123_456_789, ts.getNanos());
        Check.eq("toLocalDateTime 往返无损", ldt, ts.toLocalDateTime());
        Check.eq("getTime 丢了纳秒", 123L, ts.getTime() % 1000);

        Instant back = ts.toInstant();
        Console.out("Timestamp.from(instant)", Timestamp.from(back));
        Check.eq("Instant 往返无损", back, Timestamp.from(back).toInstant());

        Console.blank();
        Console.note("Timestamp.valueOf(String) 也能解析带小数秒的字符串：");
        Console.out("valueOf(\"2024-01-01 00:00:00.5\")", Timestamp.valueOf("2024-01-01 00:00:00.5").getNanos());
    }

    private static void nanosAndEqualsTrap() {
        Console.section("4.5 三个必须知道的坑");

        Console.point("坑 1：getTime() 丢纳秒（上面已验证）");

        Console.blank();
        Console.point("坑 2：equals 不对称");
        Timestamp ts = Timestamp.valueOf(LocalDateTime.of(2024, 1, 1, 0, 0, 0));
        Date plain = new Date(ts.getTime());

        Console.out("plainDate.equals(timestamp)", plain.equals(ts));
        Console.out("timestamp.equals(plainDate)", ts.equals(plain));
        Console.note(
                "Date.equals 只比毫秒，于是“子类实例”也算相等；",
                "Timestamp.equals 看到对方不是 Timestamp 就直接返回 false。",
                "两个方向上结果相反 —— 违反 equals 契约，放进 HashSet 会出诡异问题。");

        Check.eq("Date.equals(Timestamp) 为 true", true, plain.equals(ts));
        Check.eq("Timestamp.equals(Date) 为 false", false, ts.equals(plain));

        Console.blank();
        Console.point("坑 3：compareTo 与 equals 对“相等”的定义不同");
        Timestamp zeroNanos = Timestamp.valueOf(LocalDateTime.of(2024, 1, 1, 0, 0, 0));
        Date plainSameMillis = new Date(zeroNanos.getTime());

        Console.out("ts.compareTo(plainDate)", zeroNanos.compareTo(plainSameMillis));
        Console.out("ts.equals(plainDate)", zeroNanos.equals(plainSameMillis));
        Console.note(
                "compareTo 会把对方包装成 Timestamp(毫秒, 0 纳秒) 再比较，所以返回 0；",
                "equals 要求对方也必须是 Timestamp，所以返回 false。",
                "同一对对象：排序认为“相等”，去重认为“不等”—— 这对 TreeMap/TreeSet 是灾难。");

        Check.eq("compareTo 认为相等", 0, zeroNanos.compareTo(plainSameMillis));
        Check.isFalse("equals 认为不等", zeroNanos.equals(plainSameMillis));
    }

    private static void jdbcMapping() {
        Console.section("4.6 JDBC 4.2 之后：两边都用 java.time");

        Console.table(
                new String[]{"SQL 类型", "JDBC 4.2 推荐 Java 类型", "读写方式"},
                List.of(
                        new String[]{"DATE", "LocalDate", "ps.setObject(1, localDate)"},
                        new String[]{"TIME", "LocalTime", "ps.setObject(1, localTime)"},
                        new String[]{"TIMESTAMP", "LocalDateTime", "ps.setObject(1, localDateTime)"},
                        new String[]{"TIMESTAMP WITH TIME ZONE", "OffsetDateTime", "ps.setObject(1, offsetDateTime)"},
                        new String[]{"读取", "rs.getObject(1, LocalDate.class)", "JDBC 4.2 起支持"}
                ));

        Console.note(
                "现代驱动（PostgreSQL / MySQL 8 / H2 / SQLite JDBC）都支持 setObject/getObject。",
                "这是唯一不需要手工转时区的路径 —— 推荐优先使用。");
    }

    private static void bestPractice() {
        Console.section("4.7 最佳实践");

        Console.point("实体/DTO 字段一律用 java.time 类型，绝不用 java.sql.* 或 java.util.Date。");
        Console.point("java.sql.* 只允许出现在 DAO 与 JDBC 的边界，转完立即丢弃。");
        Console.point("数据库列用 TIMESTAMP WITH TIME ZONE（或 UTC 存 TIMESTAMP）来保存“时刻”。");
        Console.point("只有“日历日期”（生日、账单日）才用 DATE + LocalDate。");

        Console.blank();
        Console.table(
                new String[]{"需求", "正确的 Java 类型", "错误的选择"},
                List.of(
                        new String[]{"下单时刻", "Instant（存库）/ OffsetDateTime（JDBC）", "Date、Timestamp"},
                        new String[]{"生日", "LocalDate", "Date"},
                        new String[]{"每天 09:00 开门", "LocalTime", "Time"},
                        new String[]{"预约时间（用户本地）", "LocalDateTime + 单独存 ZoneId", "Timestamp"}
                ));
    }
}
