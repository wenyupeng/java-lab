package com.learn.datetime.ch11_formatter;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.DecimalStyle;
import java.time.format.FormatStyle;
import java.time.format.ResolverStyle;
import java.time.format.TextStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 第 11 章 DateTimeFormatter：现代格式化与解析。
 *
 * <p>学习目标：
 * <ol>
 *   <li>记住常量和 pattern 的对应关系，能读懂 "uuuu-MM-dd'T'HH:mm:ssXXX"；</li>
 *   <li>踩一次 yyyy + STRICT 的坑，从此知道为什么该写 uuuu；</li>
 *   <li>会用 DateTimeFormatterBuilder 拼出“可选秒、可选小数”的宽松格式；</li>
 *   <li>亲手验证它是线程安全的（和第 3 章的 SimpleDateFormat 对比）。</li>
 * </ol>
 */
public final class Ch11Formatter {

    private static final ZonedDateTime SAMPLE =
            ZonedDateTime.of(2024, 3, 31, 12, 0, 0, 0, ZoneId.of("Asia/Shanghai"));

    private Ch11Formatter() {
    }

    public static void run() {
        Console.chapter(11, "DateTimeFormatter —— 格式化、解析、以及 uuuu 的由来");

        predefined();
        patterns();
        parse();
        strictTrap();
        resolverStyle();
        localized();
        builder();
        parseBest();
        decimalStyle();
        threadSafety();
        summary();
    }

    private static String safeFormat(DateTimeFormatter f, TemporalAccessor t) {
        try {
            return f.format(t);
        } catch (RuntimeException e) {
            return "不支持: " + e.getClass().getSimpleName();
        }
    }

    private static void predefined() {
        Console.section("11.1 预定义格式：能用常量就别自己拼 pattern");

        Console.out("样例", SAMPLE);

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"ISO_LOCAL_DATE", safeFormat(DateTimeFormatter.ISO_LOCAL_DATE, SAMPLE)});
        rows.add(new String[]{"ISO_LOCAL_TIME", safeFormat(DateTimeFormatter.ISO_LOCAL_TIME, SAMPLE)});
        rows.add(new String[]{"ISO_LOCAL_DATE_TIME", safeFormat(DateTimeFormatter.ISO_LOCAL_DATE_TIME, SAMPLE)});
        rows.add(new String[]{"ISO_OFFSET_DATE_TIME", safeFormat(DateTimeFormatter.ISO_OFFSET_DATE_TIME, SAMPLE)});
        rows.add(new String[]{"ISO_ZONED_DATE_TIME", safeFormat(DateTimeFormatter.ISO_ZONED_DATE_TIME, SAMPLE)});
        rows.add(new String[]{"ISO_INSTANT", safeFormat(DateTimeFormatter.ISO_INSTANT, SAMPLE)});
        rows.add(new String[]{"BASIC_ISO_DATE", safeFormat(DateTimeFormatter.BASIC_ISO_DATE, SAMPLE)});
        rows.add(new String[]{"RFC_1123_DATE_TIME", safeFormat(DateTimeFormatter.RFC_1123_DATE_TIME, SAMPLE)});
        Console.table(new String[]{"常量", "输出"}, rows);

        Console.note(
                "接口、日志、跨语言传输，优先用 ISO_* 系列 —— 它们是国际标准，不会因 Locale 变化。",
                "RFC_1123 用于 HTTP 头（Date、Last-Modified）。");

        Check.eq("ISO_LOCAL_DATE", "2024-03-31", DateTimeFormatter.ISO_LOCAL_DATE.format(SAMPLE));
        Check.eq("ISO_ZONED_DATE_TIME", "2024-03-31T12:00:00+08:00[Asia/Shanghai]",
                DateTimeFormatter.ISO_ZONED_DATE_TIME.format(SAMPLE));
        Check.eq("ISO_INSTANT 换算成 UTC", "2024-03-31T04:00:00Z",
                DateTimeFormatter.ISO_INSTANT.format(SAMPLE));
    }

    private static void patterns() {
        Console.section("11.2 pattern 字母：和 SimpleDateFormat 的差异点");

        String[][] spec = {
                {"uuuu", "年（u=年，配合 STRICT 才安全）"},
                {"yyyy", "年（year-of-era，严格模式下要求纪元字段）"},
                {"MM", "月"},
                {"dd", "日"},
                {"HH", "时（24 小时制）"},
                {"mm", "分"},
                {"ss", "秒"},
                {"SSS", "毫秒"},
                {"nnnnnnnnn", "纳秒（9 位）"},
                {"EEEE", "星期"},
                {"a", "上午/下午"},
                {"D", "一年中的第几天"},
                {"G", "纪元"},
                {"z", "时区名"},
                {"VV", "时区 ID"},
                {"XXX", "偏移 +08:00"},
                {"O", "本地化偏移 GMT+8"}
        };

        List<String[]> rows = new ArrayList<>();
        for (String[] pair : spec) {
            DateTimeFormatter f = DateTimeFormatter.ofPattern(pair[0], Locale.CHINA);
            rows.add(new String[]{pair[0], safeFormat(f, SAMPLE), pair[1]});
        }
        Console.table(new String[]{"模式", "输出", "含义"}, rows);

        Console.note(
                "核心差异：java.time 用 uuuu 表示年、用 n 表示纳秒、用 VV 表示时区 ID。",
                "SimpleDateFormat 只有 yyyy 和 SSS，没有纳秒。");

        Console.blank();
        Console.out("字面量要用单引号包起来",
                DateTimeFormatter.ofPattern("uuuu'年'MM'月'dd'日' HH:mm").format(SAMPLE));
        Check.eq("中文字面量", "2024年03月31日 12:00",
                DateTimeFormatter.ofPattern("uuuu'年'MM'月'dd'日' HH:mm").format(SAMPLE));
    }

    private static void parse() {
        Console.section("11.3 解析：把字符串变回对象");

        Console.out("parse ISO_LOCAL_DATE", LocalDate.parse("2024-03-31"));
        Console.out("formatter.parse + LocalDate::from",
                DateTimeFormatter.ISO_LOCAL_DATE.parse("2024-03-31", LocalDate::from));
        Console.out("带偏移的字符串",
                OffsetDateTime.parse("2024-03-31T12:00:00+08:00"));
        Console.out("带时区 ID 的字符串",
                ZonedDateTime.parse("2024-03-31T12:00:00+08:00[Asia/Shanghai]"));
        Console.out("Instant.parse", Instant.parse("2024-03-31T04:00:00Z"));

        Console.note(
                "解析失败会抛 DateTimeParseException（RuntimeException 的一种），",
                "异常信息里会带上出错的字符位置和整段文本，排查很方便。");
        Check.thrown("非法格式", DateTimeParseException.class, () -> LocalDate.parse("2024/03/31"));
        Check.thrown("非法日期", DateTimeParseException.class, () -> LocalDate.parse("2024-02-30"));

        try {
            LocalDate.parse("2024-02-30");
        } catch (DateTimeParseException e) {
            Console.out("异常信息示例", e.getMessage());
        }
    }

    private static void strictTrap() {
        Console.section("11.4 经典坑：STRICT 模式下 yyyy 会解析失败");

        String text = "2011-02-27";

        DateTimeFormatter smartYyyy = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        Console.out("默认(SMART) + yyyy", safeParse(smartYyyy, text));

        DateTimeFormatter strictYyyy = DateTimeFormatter.ofPattern("yyyy-MM-dd")
                .withResolverStyle(ResolverStyle.STRICT);
        Console.out("STRICT + yyyy", safeParse(strictYyyy, text));

        DateTimeFormatter strictUuuu = DateTimeFormatter.ofPattern("uuuu-MM-dd")
                .withResolverStyle(ResolverStyle.STRICT);
        Console.out("STRICT + uuuu", safeParse(strictUuuu, text));

        Console.note(
                "yyyy 是 year-of-era（“公元第几年”），严格模式下 Java 要求你同时提供纪元(era)字段，",
                "否则它无法确定这是公元前还是公元后，于是报 “Unable to obtain LocalDate”。",
                "uuuu 是 proleptic-year（纯年份），不依赖纪元，所以 STRICT 下正常工作。");

        Check.thrown("STRICT + yyyy 解析失败", DateTimeParseException.class,
                () -> LocalDate.parse(text, strictYyyy));
        Check.eq("STRICT + uuuu 成功", LocalDate.of(2011, 2, 27), LocalDate.parse(text, strictUuuu));
    }

    private static String safeParse(DateTimeFormatter f, String text) {
        try {
            return f.parse(text, LocalDate::from).toString();
        } catch (RuntimeException e) {
            return "失败: " + e.getClass().getSimpleName();
        }
    }

    private static void resolverStyle() {
        Console.section("11.5 ResolverStyle：非法日期是报错还是“帮你改”");

        DateTimeFormatter smart = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.SMART);
        DateTimeFormatter lenient = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.LENIENT);
        DateTimeFormatter strict = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

        Console.out("SMART  解析 2024-02-30", safeParse(smart, "2024-02-30"));
        Console.out("LENIENT 解析 2024-02-30", safeParse(lenient, "2024-02-30"));
        Console.out("STRICT 解析 2024-02-30", safeParse(strict, "2024-02-30"));
        Console.out("LENIENT 解析 2024-01-32", safeParse(lenient, "2024-01-32"));

        Console.note(
                "SMART（默认）：2-30 被钳制到 2-29（当月最后一天）；",
                "LENIENT：2-30 被当成 3-01（溢出进位），1-32 变成 2-01；",
                "STRICT：直接抛异常。做外部输入校验一定要用 STRICT + uuuu。");

        Check.eq("SMART 钳制到 2-29", LocalDate.of(2024, 2, 29), LocalDate.parse("2024-02-30", smart));
        Check.eq("LENIENT 溢出到 3-01", LocalDate.of(2024, 3, 1), LocalDate.parse("2024-02-30", lenient));
        Check.thrown("STRICT 抛异常", DateTimeParseException.class, () -> LocalDate.parse("2024-02-30", strict));
    }

    private static void localized() {
        Console.section("11.6 本地化格式：按用户的语言习惯输出");

        Console.out("ofLocalizedDate(FULL) zh_CN",
                DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.CHINA).format(SAMPLE));
        Console.out("ofLocalizedDate(FULL) en_US",
                DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.US).format(SAMPLE));
        Console.out("ofLocalizedDate(SHORT) de_DE",
                DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.GERMANY).format(SAMPLE));
        Console.out("ofLocalizedDateTime(MEDIUM) ja_JP",
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
                        .withLocale(Locale.JAPAN).format(SAMPLE));
        Console.out("星期几的本地化",
                TextStyle.FULL + " / " + SAMPLE.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.CHINA)
                        + " | " + SAMPLE.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US));

        Console.note(
                "ofLocalizedXxx 依赖 CLDR 数据，同一个 FormatStyle 在不同 Locale 下格式完全不同。",
                "“给用户看”用它，“给机器读”用 ISO 常量。");

        Check.eq("中文全称日期包含 2024", true,
                DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.CHINA)
                        .format(SAMPLE).contains("2024"));
    }

    private static void builder() {
        Console.section("11.7 DateTimeFormatterBuilder：拼接可选字段");

        DateTimeFormatter flexible = new DateTimeFormatterBuilder()
                .appendValue(ChronoField.YEAR, 4)
                .appendLiteral('-')
                .appendValue(ChronoField.MONTH_OF_YEAR, 2)
                .appendLiteral('-')
                .appendValue(ChronoField.DAY_OF_MONTH, 2)
                .appendLiteral(' ')
                .appendValue(ChronoField.HOUR_OF_DAY, 2)
                .appendLiteral(':')
                .appendValue(ChronoField.MINUTE_OF_HOUR, 2)
                .optionalStart()
                .appendLiteral(':')
                .appendValue(ChronoField.SECOND_OF_MINUTE, 2)
                .optionalEnd()
                .optionalStart()
                .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true)
                .optionalEnd()
                .parseDefaulting(ChronoField.SECOND_OF_MINUTE, 0)
                .parseDefaulting(ChronoField.NANO_OF_SECOND, 0)
                .toFormatter(Locale.ROOT);

        for (String text : new String[]{
                "2024-03-31 12:00",
                "2024-03-31 12:00:30",
                "2024-03-31 12:00:30.5",
                "2024-03-31 12:00:30.123456789"}) {
            Console.out(text, flexible.parse(text, LocalDateTime::from));
        }

        DateTimeFormatter monthName = new DateTimeFormatterBuilder()
                .appendText(ChronoField.MONTH_OF_YEAR, TextStyle.FULL)
                .appendLiteral(' ')
                .appendValue(ChronoField.DAY_OF_MONTH)
                .appendLiteral(", ")
                .appendValue(ChronoField.YEAR)
                .toFormatter(Locale.US);
        Console.out("月份名解析 \"March 31, 2024\"", monthName.parse("March 31, 2024", LocalDate::from));

        Console.note(
                "appendFraction(NANO_OF_SECOND, 0, 9, true) 表示“0~9 位小数，带小数点”，",
                "再配合 parseDefaulting 补上缺省值，就能同时接受 12:00、12:00:30、12:00:30.5。",
                "这是写“兼容多种输入”的解析器时最常用的套路。");

        Check.eq("缺秒时补 0", LocalDateTime.of(2024, 3, 31, 12, 0),
                flexible.parse("2024-03-31 12:00", LocalDateTime::from));
        Check.eq("9 位小数精确解析", LocalDateTime.of(2024, 3, 31, 12, 0, 30, 123_456_789),
                flexible.parse("2024-03-31 12:00:30.123456789", LocalDateTime::from));
    }

    private static void parseBest() {
        Console.section("11.8 parseBest：一个输入，多种可能");

        DateTimeFormatter f = DateTimeFormatter.ISO_DATE_TIME;
        TemporalAccessor best = f.parseBest("2024-03-31T12:00:00+08:00",
                OffsetDateTime::from, LocalDateTime::from, LocalDate::from);
        Console.out("parseBest 的结果类型", Console.typeName(best));
        Console.out("结果", best);

        TemporalAccessor best2 = f.parseBest("2024-03-31T12:00:00",
                OffsetDateTime::from, LocalDateTime::from, LocalDate::from);
        Console.out("没有偏移时退化成", Console.typeName(best2));

        Console.note(
                "按顺序尝试，谁先成功就用谁 —— 适合“时间戳可能带偏移也可能不带”的兼容场景。");

        Check.eq("带偏移时是 OffsetDateTime", OffsetDateTime.class, best.getClass());
        Check.eq("不带偏移时是 LocalDateTime", LocalDateTime.class, best2.getClass());
    }

    private static void decimalStyle() {
        Console.section("11.9 DecimalStyle：非阿拉伯数字的本地化");

        DecimalStyle arabic = DecimalStyle.of(Locale.forLanguageTag("ar-EG"));
        DateTimeFormatter f = DateTimeFormatter.ofPattern("uuuu-MM-dd").withDecimalStyle(arabic);
        String formatted = f.format(LocalDate.of(2024, 3, 31));

        Console.out("阿拉伯语数字", formatted);
        Console.out("零的字符", arabic.getZeroDigit());
        Console.note("同一个 formatter 也能把这种数字解析回来，不需要自己做字符映射。");
        Console.out("反解析", f.parse(formatted, LocalDate::from));

        Check.isFalse("输出不是 ASCII 数字", "2024-03-31".equals(formatted));
        Check.eq("能原样解析回来", LocalDate.of(2024, 3, 31), f.parse(formatted, LocalDate::from));
    }

    private static void threadSafety() {
        Console.section("11.10 线程安全：同样的并发测试，这次是 0 错误");

        DateTimeFormatter shared = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
                .withZone(ZoneOffset.UTC);
        String expected = "2023-11-14 22:13:20";

        int threads = 8;
        int iterations = 2000;
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int j = 0; j < iterations; j++) {
                        if (!expected.equals(shared.format(Instant.ofEpochMilli(1700000000000L)))) {
                            errors.incrementAndGet();
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        try {
            done.await(60, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        pool.shutdownNow();

        Console.out("并发次数", threads * iterations);
        Console.out("出错次数", errors.get());
        Console.note(
                "DateTimeFormatter 是不可变对象，可以做成 static final 常量全局共享。",
                "它内部用 StringBuilder 局部变量，不保存解析中间状态 —— 这正是 SDF 的病根。");

        Check.eq("并发格式化零错误", 0, errors.get());
    }

    private static void summary() {
        Console.blank();
        Console.point("DateTimeFormatter 不可变、线程安全，可以放心做常量。");
        Console.point("年份写 uuuu；要严格校验就 withResolverStyle(STRICT)。");
        Console.point("给人看用 ofLocalizedXxx，给机器读用 ISO_*。");
        Console.point("复杂格式用 Builder：可选段 + parseDefaulting + appendFraction。");
    }
}
