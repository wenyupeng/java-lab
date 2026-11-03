package com.learn.datetime.ch01_date;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * 第 1 章 java.util.Date：一个 long 的包装，不是“日期”。
 *
 * <p>学习目标：
 * <ol>
 *   <li>理解 Date 内部只是一个 epoch 毫秒数，本身不含时区、不含年月日；</li>
 *   <li>知道 toString() 为什么会“变”；</li>
 *   <li>认识那些已废弃的 getter 有多反直觉（年份要 +1900、月份从 0 开始）；</li>
 *   <li>体会 Date 是可变的，并因此不能当 HashMap 的 key。</li>
 * </ol>
 */
@SuppressWarnings("deprecation")
public final class Ch01LegacyDate {

    private Ch01LegacyDate() {
    }

    public static void run() {
        Console.chapter(1, "java.util.Date —— 一个 long 的包装，不是日期");

        essence();
        create();
        toStringAndTimeZone();
        deprecatedGetters();
        compare();
        mutabilityTrap();
        precision();
        toInstant();
        summary();
    }

    private static void essence() {
        Console.section("1.1 本质：内部只有一个 long");

        long millis = System.currentTimeMillis();
        Date d = new Date(millis);

        Console.out("new Date(millis)", d);
        Console.out("d.getTime()", d.getTime());
        Console.out("与传入值相等", d.getTime() == millis);

        Console.note(
                "源码里 Date 只有一个字段：private transient long fastTime;",
                "它表示“从 1970-01-01T00:00:00Z 起经过的毫秒数”，也叫 epoch 毫秒。",
                "所以 Date 回答不了这些问题：这是哪一年？几月？哪个时区？星期几？",
                "这些都必须借助 Calendar / SimpleDateFormat / 默认时区才能算出来。");

        Check.eq("纪元的毫秒值", 0L, Instant.EPOCH.toEpochMilli());
        Check.eq("getTime 是毫秒", 86400000L, new Date(86400000L).getTime());
    }

    private static void create() {
        Console.section("1.2 四种创建方式");

        Date a = new Date();
        Date b = new Date(0L);
        Date c = Date.from(Instant.parse("2024-03-31T12:00:00Z"));
        Date d = new Date(2024 - 1900, 0, 1); // 已废弃：年份减 1900，月份 0 基

        Console.out("new Date()", a);
        Console.out("new Date(0L)", b);
        Console.out("Date.from(Instant)", c);
        Console.out("new Date(124, 0, 1)", d);

        Console.note(
                "第四个构造器 new Date(int year, int month, int date) 已废弃，",
                "因为它要求传入 year-1900、month-11，几乎每个人都会写错一次。");
        Console.warn("永远不要在新代码里用 new Date(y, m, d)。");
    }

    private static void toStringAndTimeZone() {
        Console.section("1.3 时区陷阱：同一个 Date，打印出来不一样");

        Date d = Date.from(Instant.parse("2024-03-31T12:00:00Z"));
        TimeZone original = TimeZone.getDefault();

        Console.out("d.toInstant()", d.toInstant());
        Console.note("上面是此刻唯一的真相：一个时间轴上的点。下面只改变“默认时区”：");

        try {
            for (String id : List.of("UTC", "Asia/Shanghai", "America/New_York", "Australia/Sydney")) {
                TimeZone.setDefault(TimeZone.getTimeZone(id));
                Console.out("默认时区=" + id, d);
            }
        } finally {
            TimeZone.setDefault(original);
        }

        Console.note(
                "toString() 内部用默认时区和默认 Locale 去格式化，所以同一个对象会打出四种结果。",
                "结论：Date.toString() 只适合调试，绝不要拿它的输出做业务判断或存库。");

        Check.eq("换时区后 Instant 不变", "2024-03-31T12:00:00Z", d.toInstant().toString());
        Check.eq("换时区后毫秒不变", 1711886400000L, d.getTime());
    }

    private static void deprecatedGetters() {
        Console.section("1.4 废弃 getter：三个反直觉的约定");

        Date d = new Date(2024 - 1900, 2, 31, 23, 59, 59); // 2024-03-31 23:59:59 本地时间

        Console.out("getYear()", d.getYear());
        Console.out("getMonth()", d.getMonth());
        Console.out("getDate()", d.getDate());
        Console.out("getDay()", d.getDay());
        Console.out("getHours()", d.getHours());

        Console.table(
                new String[]{"方法", "返回", "真实含义", "正确算法"},
                List.of(
                        new String[]{"getYear()", "124", "年份 - 1900", "124 + 1900 = 2024"},
                        new String[]{"getMonth()", "2", "月份 0~11", "2 + 1 = 3 月"},
                        new String[]{"getDate()", "31", "当月第几天", "直接可用"},
                        new String[]{"getDay()", "0", "星期，0=周日", "0 表示星期日，不是星期一"},
                        new String[]{"getHours()", "23", "24 小时制小时", "直接可用"}
                ));

        Console.note(
                "注意 getDate() 返回的是“几号”，不是 Date 对象；",
                "getDay() 返回星期几，0 是星期日 —— 而 java.time.DayOfWeek 的 1 是星期一。",
                "这两套索引是初学者最容易混淆的地方，第 8 章会用一张表总结。");

        Check.eq("getYear 需 +1900", 2024, d.getYear() + 1900);
        Check.eq("getMonth 需 +1", 3, d.getMonth() + 1);
        Check.eq("getDay 0=周日", 0, d.getDay());
    }

    private static void compare() {
        Console.section("1.5 比较：before / after / compareTo / equals");

        Date early = new Date(1000L);
        Date late = new Date(2000L);

        Console.out("early.before(late)", early.before(late));
        Console.out("early.after(late)", early.after(late));
        Console.out("early.compareTo(late)", early.compareTo(late));
        Console.out("early.equals(new Date(1000L))", early.equals(new Date(1000L)));

        Console.note("比较的是 long 值，跟时区、Locale 都无关。");
        Check.eq("compareTo 负数表示更早", true, early.compareTo(late) < 0);
        Check.eq("同一个毫秒 equals", true, early.equals(new Date(1000L)));
    }

    private static void mutabilityTrap() {
        Console.section("1.6 可变性：Date 能改，所以不能当 Map 的 key");

        Date key = new Date(0L);
        Map<Date, String> map = new HashMap<>();
        map.put(key, "纪元");

        Console.out("put 后 map.get(key)", map.get(key));
        key.setTime(86_400_000L); // 修改 key 的 hashCode
        Console.out("setTime 后 map.get(key)", map.get(key));
        Console.out("此时 key 的内容", key);

        Console.note(
                "HashMap 用 hashCode/equals 定位桶，Date 的 hashCode 就是 long 的异或。",
                "key 被改掉之后，桶的位置变了，于是原来那条记录“找不到了”。",
                "凡是会被修改的对象，都不要当 HashMap/HashSet 的 key。");
        Console.warn("Date 不是不可变类；java.time 里的所有类型都是不可变的。");

        Check.eq("修改 key 后查不到", null, map.get(key));
    }

    private static void precision() {
        Console.section("1.7 精度与范围");

        Console.out("Date 精度", "毫秒 (1/1000 秒)");
        Console.out("Instant 精度", "纳秒 (1/1_000_000_000 秒)");
        Console.out("Date 最大值", new Date(Long.MAX_VALUE));
        Console.warn("new Date(Long.MAX_VALUE) 会显示出奇怪的年份，因为毫秒数溢出了人类日历范围。");
        Console.note("java.time.Instant 的合法范围是 ±10 亿年，远大于 Date。");
    }

    private static void toInstant() {
        Console.section("1.8 新旧 API 的桥：toInstant() / from()");

        Date d = new Date(1711886400000L);
        Instant i = d.toInstant();
        Date back = Date.from(i);

        Console.out("new Date(1711886400000L)", d);
        Console.out("d.toInstant()", i);
        Console.out("Date.from(i).equals(d)", back.equals(d));

        Console.note(
                "现代写法：需要计算就用 java.time，只在和旧接口（JDBC 驱动、老框架）",
                "交界处才转成 Date。转换方向永远是 “Date -> Instant -> java.time”。");

        Check.eq("Date 与 Instant 往返无损", d.getTime(), back.getTime());
    }

    private static void summary() {
        Console.blank();
        Console.point("Date = 毫秒数 + 默认时区显示；没有年月日，也没有不可变性。");
        Console.point("它能做的一切，java.time.Instant 都能更好、更安全地做。");
        Console.point("旧代码里看到 Date，先问：它是时间点(Instant)还是日历日期(LocalDate)？");
    }
}
