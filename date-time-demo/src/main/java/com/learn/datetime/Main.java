package com.learn.datetime;

import com.learn.datetime.ch01_date.Ch01LegacyDate;
import com.learn.datetime.ch02_calendar.Ch02Calendar;
import com.learn.datetime.ch03_format.Ch03Format;
import com.learn.datetime.ch04_sql.Ch04SqlTypes;
import com.learn.datetime.ch05_instant.Ch05Instant;
import com.learn.datetime.ch06_local.Ch06LocalTypes;
import com.learn.datetime.ch07_zoned.Ch07Zoned;
import com.learn.datetime.ch08_partial.Ch08Partial;
import com.learn.datetime.ch09_amount.Ch09DurationPeriod;
import com.learn.datetime.ch10_temporal.Ch10Temporal;
import com.learn.datetime.ch11_formatter.Ch11Formatter;
import com.learn.datetime.ch12_chrono.Ch12Chrono;
import com.learn.datetime.ch13_convert.Ch13Convert;
import com.learn.datetime.ch14_pitfalls.Ch14Pitfalls;
import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * 入口：按章节运行 Demo。
 *
 * <pre>
 *   java com.learn.datetime.Main        // 全部章节
 *   java com.learn.datetime.Main 7      // 只跑第 7 章
 *   java com.learn.datetime.Main list   // 列出章节
 * </pre>
 */
public final class Main {

    /** 一个章节：编号 + 标题 + 可执行体 */
    private record Entry(int no, String title, Runnable body) {
    }

    private static final List<Entry> CHAPTERS = List.of(
            new Entry(1, "java.util.Date —— 一个 long 的包装，不是日期", Ch01LegacyDate::run),
            new Entry(2, "Calendar / GregorianCalendar —— 字段容器与 0 基陷阱", Ch02Calendar::run),
            new Entry(3, "SimpleDateFormat / DateFormat —— 格式化与三个大坑", Ch03Format::run),
            new Entry(4, "java.sql.Date / Time / Timestamp —— 数据库边界", Ch04SqlTypes::run),
            new Entry(5, "Instant / Clock —— 时间轴上绝对的一点", Ch05Instant::run),
            new Entry(6, "LocalDate / LocalTime / LocalDateTime —— 墙上时间", Ch06LocalTypes::run),
            new Entry(7, "ZoneId / ZonedDateTime —— 时区、偏移与夏令时", Ch07Zoned::run),
            new Entry(8, "Year / YearMonth / MonthDay / DayOfWeek / Month", Ch08Partial::run),
            new Entry(9, "Duration / Period / ChronoUnit —— 量一段时间", Ch09DurationPeriod::run),
            new Entry(10, "temporal 包 —— 字段、单位、范围与调节器", Ch10Temporal::run),
            new Entry(11, "DateTimeFormatter —— 格式化、解析与 uuuu", Ch11Formatter::run),
            new Entry(12, "chrono 包 —— 日本历、民国历、佛历、伊斯兰历", Ch12Chrono::run),
            new Entry(13, "转换矩阵 —— 新旧类型、数据库、字符串互转", Ch13Convert::run),
            new Entry(14, "17 个真实踩过的坑 —— 上线前自查清单", Ch14Pitfalls::run)
    );

    private Main() {
    }

    public static void main(String[] args) {
        List<Entry> selected = select(args);
        if (selected == null) {
            return;
        }

        banner();
        int broken = 0;
        for (Entry entry : selected) {
            long start = System.nanoTime();
            try {
                entry.body().run();
            } catch (RuntimeException | Error e) {
                broken++;
                System.out.println();
                System.out.println("  !!! 第 " + entry.no() + " 章运行失败：" + e);
                e.printStackTrace(System.out);
            }
            long millis = (System.nanoTime() - start) / 1_000_000;
            System.out.printf("%n  [第 %02d 章结束，用时 %d ms]%n", entry.no(), millis);
        }

        boolean allChecksPassed = Check.report();
        Console.blank();
        System.out.println("  提示：单独运行某一章  ->  .\\run.ps1 <章节号>");
        Console.blank();

        if (broken > 0 || !allChecksPassed) {
            System.exit(1);
        }
    }

    /** 解析命令行参数；返回 null 表示已经处理完（列出章节或打印帮助），不需要继续跑 */
    private static List<Entry> select(String[] args) {
        if (args.length == 0) {
            return CHAPTERS;
        }
        String arg = args[0].trim();
        switch (arg) {
            case "list", "-l", "--list" -> {
                listChapters();
                return null;
            }
            case "help", "-h", "--help" -> {
                usage();
                return null;
            }
            case "all", "ALL" -> {
                return CHAPTERS;
            }
            default -> {
                // fall through
            }
        }
        try {
            int no = Integer.parseInt(arg);
            for (Entry e : CHAPTERS) {
                if (e.no() == no) {
                    return List.of(e);
                }
            }
            System.out.println("没有第 " + no + " 章。");
            listChapters();
            return null;
        } catch (NumberFormatException e) {
            usage();
            return null;
        }
    }

    private static void listChapters() {
        System.out.println();
        System.out.println("  本 Demo 一共 " + CHAPTERS.size() + " 章：");
        for (Entry e : CHAPTERS) {
            System.out.printf("   %2d. %s%n", e.no(), e.title());
        }
        System.out.println();
    }

    private static void usage() {
        System.out.println();
        System.out.println("  用法：");
        System.out.println("    .\\run.ps1           运行全部章节");
        System.out.println("    .\\run.ps1 7         只运行第 7 章");
        System.out.println("    .\\run.ps1 list      列出所有章节");
        System.out.println();
        System.out.println("  等价的手工命令：");
        System.out.println("    javac -encoding UTF-8 -d target/classes (所有 .java)");
        System.out.println("    java -cp target/classes com.learn.datetime.Main 7");
        System.out.println();
    }

    private static void banner() {
        String bar = "=".repeat(78);
        System.out.println();
        System.out.println(bar);
        System.out.println("  Java 日期时间完全指南 · 可运行 Demo");
        System.out.println(bar);
        Console.out("JDK", System.getProperty("java.version") + " / " + System.getProperty("java.vendor"));
        Console.out("操作系统", System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        Console.out("默认时区", ZoneId.systemDefault());
        Console.out("默认 Locale", Locale.getDefault());
        Console.out("当前时刻", Instant.now().truncatedTo(ChronoUnit.MILLIS));
        Console.out("当前本地时间", LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        Console.note("默认时区与 Locale 因机器而异；本 Demo 涉及具体时区的断言都显式指定了时区。");
    }
}
