package com.learn.datetime.ch03_format;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 第 3 章 SimpleDateFormat / DateFormat：把毫秒变成人话。
 *
 * <p>学习目标：
 * <ol>
 *   <li>掌握常用模式字母，能读懂别人写的 pattern；</li>
 *   <li>知道默认是宽松解析，会静默接受非法输入和尾随垃圾字符；</li>
 *   <li>知道它不是线程安全的，并能亲手复现；</li>
 *   <li>踩一次 YYYY（周历年）的跨年 bug。</li>
 * </ol>
 */
public final class Ch03Format {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final TimeZone SHANGHAI_TZ = TimeZone.getTimeZone("Asia/Shanghai");

    private Ch03Format() {
    }

    public static void run() {
        Console.chapter(3, "SimpleDateFormat / DateFormat —— 格式化、解析，以及它的三个大坑");

        dateTime();
        formatAndParse();
        lenient();
        locale();
        factory();
        weekYearTrap();
        threadSafety();
        limits();
    }

    /** 固定的样例时间：2024-03-31T12:00:00Z（上海时间 20:00，星期日） */
    private static Date sample() {
        return Date.from(LocalDateTime.of(2024, 3, 31, 20, 0, 0).atZone(SHANGHAI).toInstant());
    }

    private static String fmt(String pattern, Date date, Locale locale) {
        SimpleDateFormat sdf = new SimpleDateFormat(pattern, locale);
        sdf.setTimeZone(SHANGHAI_TZ);
        return sdf.format(date);
    }

    private static void dateTime() {
        Console.section("3.1 先分清 DateFormat 和 SimpleDateFormat");

        Console.note(
                "DateFormat        抽象类，负责“按某个 Locale 的惯例”格式化；",
                "SimpleDateFormat  它的实现类，负责“按你写的 pattern”格式化。",
                "DateFormat.getDateInstance(...) 返回的通常就是一个 SimpleDateFormat。");

        DateFormat df = DateFormat.getDateInstance(DateFormat.DEFAULT, Locale.CHINA);
        Console.out("getDateInstance 实际类型", df.getClass().getName());
        Check.isTrue("工厂返回 SimpleDateFormat", df instanceof SimpleDateFormat);
    }

    private static void formatAndParse() {
        Console.section("3.2 模式字母：一张表看懂 pattern");

        Date d = sample();
        String[][] spec = {
                {"yyyy", "年（4 位）"},
                {"MM", "月（2 位）"},
                {"dd", "日（2 位）"},
                {"HH", "时（24 小时制）"},
                {"hh", "时（12 小时制）"},
                {"mm", "分"},
                {"ss", "秒"},
                {"SSS", "毫秒（3 位）"},
                {"EEEE", "星期全称"},
                {"a", "上午/下午"},
                {"D", "一年中的第几天"},
                {"w", "一年中的第几周"},
                {"G", "纪元"},
                {"z", "时区名"},
                {"Z", "时区偏移 +0800"},
                {"X", "ISO 偏移 +08"}
        };

        List<String[]> rows = new ArrayList<>();
        for (String[] pair : spec) {
            rows.add(new String[]{pair[0], fmt(pair[0], d, Locale.CHINA), pair[1]});
        }
        Console.table(new String[]{"模式", "本例输出", "含义"}, rows);

        Console.blank();
        Console.out("样例时间", "2024-03-31T20:00:00+08:00 星期日");
        Console.out("完整 pattern", "yyyy-MM-dd HH:mm:ss.SSS EEEE z");
        Console.out("输出", fmt("yyyy-MM-dd HH:mm:ss.SSS EEEE z", d, Locale.CHINA));

        Console.note(
                "pattern 里凡是 a~z / A~Z 的字母都是“模式字母”，必须原样保留；",
                "想输出字面量字母，用单引号包起来，例如 \"yyyy'年'T'at'HH:mm\"。",
                "中文字符（年月日）不是字母，可以直接写在 pattern 里。");
    }

    private static void lenient() {
        Console.section("3.3 宽松解析：2 月 30 日和尾随垃圾都能“成功”");

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setTimeZone(SHANGHAI_TZ);
        sdf.setLenient(true);

        try {
            Date bad = sdf.parse("2024-02-30");
            Console.out("parse(\"2024-02-30\")", bad.toInstant());
            Console.warn("2 月 30 日被静默改成 3 月 1 日，没有报错！");
            Check.eq("宽松模式把 2-30 变成 3-01",
                    LocalDate.of(2024, 3, 1), toLocalDate(bad));
        } catch (ParseException e) {
            Console.err("意料之外: " + e.getMessage());
        }

        try {
            Date trailing = sdf.parse("2024-03-31 爱咋咋地");
            Console.out("parse(\"2024-03-31 爱咋咋地\")", trailing.toInstant());
            Console.warn("尾随的垃圾字符被直接忽略，解析“成功”了。");
        } catch (ParseException e) {
            Console.err("意料之外: " + e.getMessage());
        }

        Console.blank();
        Console.point("正确姿势：setLenient(false) + 检查解析位置");
        SimpleDateFormat strict = new SimpleDateFormat("yyyy-MM-dd");
        strict.setTimeZone(SHANGHAI_TZ);
        strict.setLenient(false);
        Check.thrown("严格模式解析 2024-02-30", ParseException.class, () -> strict.parse("2024-02-30"));
        Check.thrown("严格模式解析 2024-13-01", ParseException.class, () -> strict.parse("2024-13-01"));

        Console.note(
                "即使 setLenient(false)，parse(String) 也不要求消费完整个字符串，",
                "要严格校验，请用 parse(String, ParsePosition) 并检查 getIndex()。");
    }

    private static LocalDate toLocalDate(Date date) {
        return date.toInstant().atZone(SHANGHAI).toLocalDate();
    }

    private static void locale() {
        Console.section("3.4 Locale：同一个 pattern，不同语言的输出");

        Date d = sample();
        String pattern = "yyyy年M月d日 EEEE";
        Console.out("Locale.CHINA", fmt(pattern, d, Locale.CHINA));
        Console.out("Locale.US", fmt("EEEE, MMMM d, yyyy", d, Locale.US));
        Console.out("Locale.GERMANY", fmt("EEEE, d. MMMM yyyy", d, Locale.GERMANY));
        Console.out("Locale.JAPAN", fmt("yyyy年M月d日(E)", d, Locale.JAPAN));

        Console.note(
                "同一个 Date，在 zh_CN 下是“星期日”，在 en_US 下是“Sunday”。",
                "所以任何“给人看”的格式化，都必须显式传 Locale，不能依赖机器默认值。");
    }

    private static void factory() {
        Console.section("3.5 DateFormat 工厂：不写 pattern，按惯例输出");

        Date d = sample();
        int[] styles = {DateFormat.FULL, DateFormat.LONG, DateFormat.MEDIUM, DateFormat.SHORT};
        String[] names = {"FULL", "LONG", "MEDIUM", "SHORT"};

        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < styles.length; i++) {
            DateFormat cn = DateFormat.getDateInstance(styles[i], Locale.CHINA);
            DateFormat us = DateFormat.getDateInstance(styles[i], Locale.US);
            cn.setTimeZone(SHANGHAI_TZ);
            us.setTimeZone(SHANGHAI_TZ);
            rows.add(new String[]{names[i], cn.format(d), us.format(d)});
        }
        Console.table(new String[]{"样式", "Locale.CHINA", "Locale.US"}, rows);

        DateFormat dateTime = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM, Locale.US);
        dateTime.setTimeZone(SHANGHAI_TZ);
        Console.out("getDateTimeInstance", dateTime.format(d));

        Console.note("想“跟系统/浏览器一致”就用工厂；想“固定格式（如存库、接口）”就用 pattern 或 ISO 格式。");
    }

    private static void weekYearTrap() {
        Console.section("3.6 跨年 bug：YYYY 是“周历年”，不是“年”");

        Date newYear2021 = Date.from(LocalDate.of(2021, 1, 1).atTime(12, 0).atZone(SHANGHAI).toInstant());
        Date endOf2024 = Date.from(LocalDate.of(2024, 12, 30).atTime(12, 0).atZone(SHANGHAI).toInstant());

        // 这里固定用 Locale.UK：周一为一周之首、一周至少 4 天算第 1 周（即 ISO-8601 规则）
        Locale isoWeek = Locale.UK;

        Console.out("2021-01-01 用 yyyy-MM-dd", fmt("yyyy-MM-dd", newYear2021, isoWeek));
        Console.out("2021-01-01 用 YYYY-MM-dd", fmt("YYYY-MM-dd", newYear2021, isoWeek));
        Console.out("2024-12-30 用 yyyy-MM-dd", fmt("yyyy-MM-dd", endOf2024, isoWeek));
        Console.out("2024-12-30 用 YYYY-MM-dd", fmt("YYYY-MM-dd", endOf2024, isoWeek));

        Console.note(
                "Y 是 week-based-year（周历年），它跟着“周”走，不跟着“月”走：",
                "2021-01-01 属于 2020 年的第 53 周，所以 YYYY 打出 2020；",
                "2024-12-30 属于 2025 年的第 1 周，所以 YYYY 打出 2025。",
                "元旦前后的数据被算到隔壁年份 —— 这就是经典的跨年统计 bug。");
        Console.note(
                "更坑的是：一周从周几开始、几天算第 1 周，由 Locale 决定。",
                "上面用 Locale.UK（ISO 规则）；换成 zh_CN 结果还会变，所以你连“错得稳定”都做不到。");
        Console.point("99% 的业务场景要的是小写 yyyy（java.time 里写作 uuuu）。");

        Check.eq("YYYY 把 2021-01-01 解析成 2020", "2020-01-01", fmt("YYYY-MM-dd", newYear2021, isoWeek));
        Check.eq("YYYY 把 2024-12-30 解析成 2025", "2025-12-30", fmt("YYYY-MM-dd", endOf2024, isoWeek));
        Check.eq("yyyy 才是正确的年", "2021-01-01", fmt("yyyy-MM-dd", newYear2021, isoWeek));
    }

    private static void threadSafety() {
        Console.section("3.7 线程安全：8 个线程共用一个实例会发生什么");

        SimpleDateFormat shared = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        shared.setTimeZone(TimeZone.getTimeZone("UTC"));

        String expectedText = "2023-11-14 22:13:20";           // 1700000000000 的 UTC 表示
        long expectedMillis = 1711886400000L;                  // 2024-03-31 12:00:00 UTC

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
                        try {
                            if (!expectedText.equals(shared.format(new Date(1700000000000L)))) {
                                errors.incrementAndGet();
                            }
                            if (shared.parse("2024-03-31 12:00:00").getTime() != expectedMillis) {
                                errors.incrementAndGet();
                            }
                        } catch (Throwable t) {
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

        Console.out("并发次数", threads * iterations * 2);
        Console.out("出错次数", errors.get());
        if (errors.get() == 0) {
            Console.warn("本次没有复现 —— 但这不是“线程安全”的证明，只是没撞上。");
            Console.note("SDF 内部用 Calendar 保存解析中间状态，多线程会互相覆盖。");
        } else {
            Console.warn("复现成功：同一实例在并发下会返回错误结果或抛异常。");
        }

        Console.blank();
        Console.point("三种修复方式：");
        Console.code("1) 每次调用都 new SimpleDateFormat(...)      // 简单但浪费");
        Console.code("2) 用 ThreadLocal<SimpleDateFormat>            // 老项目常见");
        Console.code("3) 改用 DateTimeFormatter（不可变、线程安全）  // 推荐，见第 11 章");

        Check.eq("DateTimeFormatter 同样能格式化并保证正确",
                "2024-03-31",
                java.time.format.DateTimeFormatter.ISO_LOCAL_DATE.format(LocalDate.of(2024, 3, 31)));
    }

    private static void limits() {
        Console.section("3.8 它的能力边界");

        Console.table(
                new String[]{"做不到 / 做不好", "说明"},
                List.of(
                        new String[]{"纳秒精度", "SimpleDateFormat 只有 SSS 毫秒"},
                        new String[]{"不可变 & 线程安全", "内部状态可变"},
                        new String[]{"时区对象模型", "只有字符串时区 ID，无法拿到 DST 规则"},
                        new String[]{"解析成 java.time 类型", "只能产出 Date，还要再转一次"},
                        new String[]{"ISO 标准格式", "要自己拼 yyyy-MM-dd'T'HH:mm:ssXXX"}
                ));

        Console.point("新代码统一用 java.time.format.DateTimeFormatter（第 11 章）。");
        Console.point("只在维护遗留代码、或第三方 API 只认 SimpleDateFormat 时使用它。");
    }
}
