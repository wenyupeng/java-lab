package com.learn.datetime.ch12_chrono;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.LocalDate;
import java.time.chrono.ChronoLocalDate;
import java.time.chrono.Chronology;
import java.time.chrono.HijrahDate;
import java.time.chrono.IsoChronology;
import java.time.chrono.JapaneseDate;
import java.time.chrono.JapaneseEra;
import java.time.chrono.MinguoDate;
import java.time.chrono.ThaiBuddhistDate;
import java.time.format.TextStyle;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.Locale;

/**
 * 第 12 章 java.time.chrono：非 ISO 的日历系统。
 *
 * <p>学习目标：
 * <ol>
 *   <li>知道 JDK 自带哪些日历（ISO、Japanese、Hijrah、Minguo、ThaiBuddhist）；</li>
 *   <li>会用 Chronology 在“ISO 日期”和“本地日历日期”之间转换；</li>
 *   <li>记住一条铁律：存储交换用 ISO，只在展示层转成本地日历。</li>
 * </ol>
 */
public final class Ch12Chrono {

    /** 用来演示的日期：2024-03-31（日本令和 6 年、民国 113 年、佛历 2567 年） */
    private static final LocalDate DATE = LocalDate.of(2024, 3, 31);

    private Ch12Chrono() {
    }

    public static void run() {
        Console.chapter(12, "chrono 包 —— 日本历、民国历、佛历、伊斯兰历");

        available();
        japanese();
        others();
        conversion();
        rules();
        summary();
    }

    private static void available() {
        Console.section("12.1 JDK 自带的日历系统");

        Console.out("演示日期（ISO）", DATE);

        List<String[]> rows = new java.util.ArrayList<>();
        for (Chronology c : Chronology.getAvailableChronologies()) {
            rows.add(new String[]{c.getId(), c.getCalendarType(), String.valueOf(c.eraOf(1))});
        }
        Console.table(new String[]{"Chronology ID", "calendarType", "第 1 纪元"}, rows);

        Console.note(
                "getAvailableChronologies() 返回当前 JDK 支持的日历实现，通常就是上面这 5 个。",
                "Chronology.of(String) 按 ID 取，找不到会抛 DateTimeException。");

        Check.eq("ISO 日历 ID", "ISO", Chronology.of("ISO").getId());
        Check.isTrue("包含日本历", Chronology.getAvailableChronologies().stream()
                .anyMatch(c -> c.getId().equals("Japanese")));
        Check.thrown("未知日历 ID", java.time.DateTimeException.class, () -> Chronology.of("Mayan"));
    }

    private static void japanese() {
        Console.section("12.2 日本历：令和几年？");

        JapaneseDate jd = JapaneseDate.from(DATE);
        Console.out("JapaneseDate.from(2024-03-31)", jd);
        Console.out("getEra()", jd.getEra());
        Console.out("get(ERA)", jd.get(ChronoField.ERA));
        Console.out("get(YEAR_OF_ERA)", jd.get(ChronoField.YEAR_OF_ERA));
        Console.out("get(YEAR)", jd.get(ChronoField.YEAR));
        Console.out("getChronology()", jd.getChronology());
        Console.out("lengthOfMonth()", jd.lengthOfMonth());

        Console.blank();
        var rows = new java.util.ArrayList<String[]>();
        for (JapaneseEra era : JapaneseEra.values()) {
            String name;
            try {
                name = era.getDisplayName(TextStyle.FULL, Locale.JAPAN);
            } catch (RuntimeException e) {
                name = "?";
            }
            rows.add(new String[]{String.valueOf(era.getValue()), era.toString(), name});
        }
        Console.table(new String[]{"ERA 值", "枚举名", "日文名"}, rows);

        Console.note(
                "注意 get(YEAR) 返回的是 ISO 年份 2024，get(YEAR_OF_ERA) 才是年号内的 6。",
                "JapaneseEra 的 ERA 值不是从 0 开始：明治 = -1，大正 = 0，昭和 = 1，平成 = 2，令和 = 3。",
                "所以判断“是不是令和”请比较枚举，不要比较魔法数字。");

        Check.eq("2024 年是令和 6 年", 6, jd.get(ChronoField.YEAR_OF_ERA));
        Check.eq("纪元是令和", JapaneseEra.REIWA, jd.getEra());
        Check.eq("转回 ISO 日期", DATE, LocalDate.from(jd));
    }

    private static void others() {
        Console.section("12.3 民国历 / 佛历 / 伊斯兰历");

        MinguoDate minguo = MinguoDate.from(DATE);
        Console.out("MinguoDate（民国）", minguo);
        Console.out("  年 = ISO 年 - 1911", minguo.get(ChronoField.YEAR));

        ThaiBuddhistDate thai = ThaiBuddhistDate.from(DATE);
        Console.out("ThaiBuddhistDate（佛历）", thai);
        Console.out("  年 = ISO 年 + 543", thai.get(ChronoField.YEAR));

        HijrahDate hijrah = HijrahDate.from(DATE);
        Console.out("HijrahDate（伊斯兰历）", hijrah);
        Console.out("  年 / 月 / 日", hijrah.get(ChronoField.YEAR) + " / "
                + hijrah.get(ChronoField.MONTH_OF_YEAR) + " / " + hijrah.get(ChronoField.DAY_OF_MONTH));

        Console.note(
                "伊斯兰历一年约 354 天，所以同样的公历日期在伊斯兰历里每年都会“提前”约 11 天。",
                "JDK 默认用 umalqura 变体，不同国家的算法可能有 1 天差异 —— 涉及时务必和业务方确认。");

        Check.eq("民国 113 年", 113, minguo.get(ChronoField.YEAR));
        Check.eq("佛历 2567 年", 2567, thai.get(ChronoField.YEAR));
        Check.eq("民国年 = ISO - 1911", DATE.getYear() - 1911, minguo.get(ChronoField.YEAR));
        Check.eq("佛历年 = ISO + 543", DATE.getYear() + 543, thai.get(ChronoField.YEAR));
    }

    private static void conversion() {
        Console.section("12.4 互转：ChronoLocalDate <-> LocalDate");

        Chronology japanese = Chronology.of("Japanese");
        ChronoLocalDate converted = japanese.date(DATE);

        Console.out("japanese.date(2024-03-31)", converted);
        Console.out("converted.getClass()", converted.getClass().getSimpleName());
        Console.out("LocalDate.from(converted)", LocalDate.from(converted));
        Console.out("converted.toEpochDay()", converted.toEpochDay());

        Console.out("japanese.dateNow()", japanese.dateNow());
        Console.out("Chronology.ofLocale(ja-JP-u-ca-japanese)",
                Chronology.ofLocale(Locale.forLanguageTag("ja-JP-u-ca-japanese")).getId());
        Console.out("Chronology.ofLocale(Locale.JAPAN)", Chronology.ofLocale(Locale.JAPAN).getId());
        Console.out("IsoChronology.INSTANCE.dateNow()", IsoChronology.INSTANCE.dateNow());

        Console.note(
                "Chronology.ofLocale 只有 Locale 带日历扩展（-u-ca-japanese）时才返回非 ISO 日历，",
                "光有 Locale.JAPAN 是不够的 —— 这也是很多国际化的坑。");

        Check.eq("转换后仍是同一天", DATE, LocalDate.from(converted));
        Check.eq("epochDay 一致", DATE.toEpochDay(), converted.toEpochDay());
        Check.eq("ja-JP-u-ca-japanese 得到日本历", "Japanese",
                Chronology.ofLocale(Locale.forLanguageTag("ja-JP-u-ca-japanese")).getId());
        Check.eq("Locale.JAPAN 仍是 ISO", "ISO", Chronology.ofLocale(Locale.JAPAN).getId());
    }

    private static void rules() {
        Console.section("12.5 工程实践：什么时候该用 chrono");

        Console.table(
                new String[]{"场景", "做法"},
                List.of(
                        new String[]{"存数据库 / 传接口", "一律 ISO-8601（LocalDate/Instant），绝不存 ChronoLocalDate"},
                        new String[]{"给日本用户显示年号", "展示层用 JapaneseDate.from(date) 转一下"},
                        new String[]{"计算年龄、工期", "用 ISO 日历，chrono 只负责显示"},
                        new String[]{"伊斯兰历节日", "用 HijrahDate 计算，但要确认算法变体和时区"}
                ));

        Console.point("原因：ChronoLocalDate 只能和“同一种日历”的日期比较，");
        Console.point("不能直接和 LocalDate 比大小、排序、存库，否则处处要转换。");

        Console.note(
                "JDK 自己的 javadoc 明确建议：应用代码里尽量只用 LocalDate，",
                "把 ChronoLocalDate 限制在“本地化展示”这一层。");

        ChronoLocalDate jd = JapaneseDate.from(DATE);
        Check.isTrue("ChronoLocalDate 仍可比较（同一日历内）",
                jd.compareTo(JapaneseDate.from(DATE.plusDays(1))) < 0);
        Check.eq("长度仍一致", DATE.lengthOfMonth(), jd.lengthOfMonth());
    }

    private static void summary() {
        Console.blank();
        Console.point("JDK 自带 5 种日历：ISO / Japanese / Hijrah / Minguo / ThaiBuddhist。");
        Console.point("Chronology.date(LocalDate) 转过去，LocalDate.from(...) 转回来。");
        Console.point("存储永远用 ISO，只在展示层按用户 Locale 转成本地日历。");
        Console.point("日本历的 ERA 值不是 0 基，判断年号请用 JapaneseEra 枚举。");
    }
}
