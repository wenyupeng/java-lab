package com.learn.datetime.ch07_zoned;

import com.learn.datetime.support.Check;
import com.learn.datetime.support.Console;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * 第 7 章 ZoneId / ZoneOffset / ZonedDateTime / OffsetDateTime：把“墙上时间”钉到时间轴上。
 *
 * <p>本章是整套 API 的核心。学习目标：
 * <ol>
 *   <li>能用一句话说清 Instant、LocalDateTime、ZonedDateTime 三者的差别；</li>
 *   <li>理解“偏移(offset)”和“时区(zone)”不是一回事；</li>
 *   <li>亲眼看到夏令时的 gap（不存在的时间）和 overlap（出现两次的时间）；</li>
 *   <li>知道 plusDays 和 plusHours 在夏令时那天为什么不一样；</li>
 *   <li>分清 equals / isEqual / withZoneSameInstant 的语义。</li>
 * </ol>
 */
public final class Ch07Zoned {

    /** 用一个真实存在的夏令时时区做实验：澳大利亚悉尼（南半球，4 月回拨、10 月前拨） */
    private static final ZoneId SYDNEY = ZoneId.of("Australia/Sydney");
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private Ch07Zoned() {
    }

    public static void run() {
        Console.chapter(7, "ZoneId / ZonedDateTime —— 时区、偏移与夏令时");

        model();
        zoneId();
        zoneOffset();
        createZoned();
        dstGap();
        dstOverlap();
        plusDaysVsPlusHours();
        zoneRules();
        offsetTypes();
        equality();
        summary();
    }

    private static void model() {
        Console.section("7.1 三层模型：同一个瞬间的三种描述");

        Instant instant = Instant.parse("2024-03-31T12:00:00Z");

        Console.out("① Instant（时间轴）", instant);
        Console.out("② 上海墙上时间", LocalDateTime.ofInstant(instant, SHANGHAI));
        Console.out("③ 上海带时区", instant.atZone(SHANGHAI));
        Console.out("   悉尼带时区", instant.atZone(SYDNEY));

        Console.table(
                new String[]{"类型", "知道“何时”吗", "知道“钟面”吗", "用途"},
                List.of(
                        new String[]{"Instant", "知道", "不知道", "存储、传输、比较"},
                        new String[]{"LocalDateTime", "不知道", "知道", "用户输入的本地时间"},
                        new String[]{"ZonedDateTime", "知道", "知道", "展示、跨时区换算"},
                        new String[]{"OffsetDateTime", "知道（偏移）", "知道", "JDBC / 接口传输"}
                ));

        Console.note(
                "三者其实是同一件事的三种投影。换算公式：",
                "  Instant + ZoneId            = ZonedDateTime",
                "  ZonedDateTime.toInstant()   = Instant",
                "  ZonedDateTime.toLocalDateTime() = 墙上时间",
                "关键：LocalDateTime 单独存在时，缺的就是那个 ZoneId。");

        Check.eq("上海是 20:00", LocalTime.of(20, 0), instant.atZone(SHANGHAI).toLocalTime());
        Check.eq("悉尼是 23:00", LocalTime.of(23, 0), instant.atZone(SYDNEY).toLocalTime());
        Check.eq("三个对象指向同一瞬间", instant, instant.atZone(SHANGHAI).toInstant());
    }

    private static void zoneId() {
        Console.section("7.2 ZoneId：时区的“名字”");

        Console.out("可用时区数量", ZoneId.getAvailableZoneIds().size());
        Console.out("ZoneId.systemDefault()", ZoneId.systemDefault());
        Console.out("ZoneId.of(\"Asia/Shanghai\")", ZoneId.of("Asia/Shanghai"));
        Console.out("ZoneId.of(\"UTC\")", ZoneId.of("UTC"));
        Console.out("ZoneId.of(\"+08:00\") 的真实类型", Console.typeName(ZoneId.of("+08:00")));
        Console.out("ZoneId.of(\"UTC+08:00\")", ZoneId.of("UTC+08:00"));
        Console.out("  .normalized()", ZoneId.of("UTC+08:00").normalized());

        Console.note(
                "ZoneId 有两种实现：",
                "  ZoneRegion  有名字的地区时区（Asia/Shanghai），带完整的夏令时历史规则；",
                "  ZoneOffset  纯偏移（+08:00），永远固定，没有夏令时。",
                "所以 ZoneId.of(\"+08:00\") 拿到的其实是 ZoneOffset。");

        Console.blank();
        Console.point("致命对比：无效时区 ID 的处理方式");
        Check.thrown("ZoneId.of(拼错) 立刻抛异常", DateTimeException.class, () -> ZoneId.of("Asia/Shangai"));
        TimeZone silent = TimeZone.getTimeZone("Asia/Shangai");
        Console.out("TimeZone.getTimeZone(拼错)", silent.getID());
        Console.warn("TimeZone.getTimeZone 对无效 ID 会静默返回 GMT —— 线上时区错了都不报错。");

        Check.eq("ZoneId.of 精确匹配", "Asia/Shanghai", ZoneId.of("Asia/Shanghai").getId());
    }

    private static void zoneOffset() {
        Console.section("7.3 ZoneOffset：纯偏移，范围 ±18:00");

        Console.out("ZoneOffset.ofHours(8)", ZoneOffset.ofHours(8));
        Console.out("ZoneOffset.of(\"+08:00\")", ZoneOffset.of("+08:00"));
        Console.out("ZoneOffset.ofHoursMinutes(5, 30)", ZoneOffset.ofHoursMinutes(5, 30));
        Console.out("ZoneOffset.ofTotalSeconds(28800)", ZoneOffset.ofTotalSeconds(28800));
        Console.out("getTotalSeconds()", ZoneOffset.ofHours(8).getTotalSeconds());
        Console.out("ZoneOffset.UTC", ZoneOffset.UTC);
        Console.out("MAX / MIN", ZoneOffset.MAX + " / " + ZoneOffset.MIN);

        Console.note(
                "偏移必须带符号且精确到分：\"+8\" 是非法的，\"+08:00\" 才合法。",
                "地球上合法的偏移只有 18 小时范围内那几十个值。");

        Check.thrown("+19:00 超出范围", DateTimeException.class, () -> ZoneOffset.ofHours(19));
        Check.eq("+08:00 与 ofHours(8) 相等", ZoneOffset.ofHours(8), ZoneId.of("+08:00"));
        Check.eq("总秒数", 28800, ZoneOffset.ofHours(8).getTotalSeconds());
    }

    private static void createZoned() {
        Console.section("7.4 创建 ZonedDateTime 的五种方式");

        ZonedDateTime a = ZonedDateTime.now(SHANGHAI);
        ZonedDateTime b = ZonedDateTime.of(2024, 3, 31, 12, 0, 0, 0, SHANGHAI);
        ZonedDateTime c = LocalDateTime.of(2024, 3, 31, 12, 0).atZone(SHANGHAI);
        ZonedDateTime d = Instant.parse("2024-03-31T04:00:00Z").atZone(SHANGHAI);
        ZonedDateTime e = ZonedDateTime.parse("2024-03-31T12:00:00+08:00[Asia/Shanghai]");

        Console.out("now(zone)", a);
        Console.out("of(...)", b);
        Console.out("LocalDateTime.atZone()", c);
        Console.out("Instant.atZone()", d);
        Console.out("parse(ISO)", e);

        Console.out("getZone()", b.getZone());
        Console.out("getOffset()", b.getOffset());
        Console.out("toLocalDate()", b.toLocalDate());
        Console.out("toLocalTime()", b.toLocalTime());
        Console.out("toInstant()", b.toInstant());

        Console.note(
                "of()/.atZone() 传的是“墙上时间”，会按规则解释成本地时刻；",
                "atZone 来自 Instant 时则是纯粹换时区显示，瞬间不变。");

        Check.eq("b、c、d、e 是同一瞬间", b.toInstant(), e.toInstant());
        Check.eq("偏移 +08:00", ZoneOffset.ofHours(8), b.getOffset());
        Check.eq("墙上时间", LocalDateTime.of(2024, 3, 31, 12, 0), b.toLocalDateTime());
    }

    // ---------------------------------------------------------------- 夏令时

    /** 取 2026 年悉尼的两次切换：4 月回拨（overlap）、10 月前拨（gap） */
    private static ZoneOffsetTransition[] transitions2026() {
        ZoneRules rules = SYDNEY.getRules();
        ZoneOffsetTransition autumn = rules.nextTransition(Instant.parse("2026-01-01T00:00:00Z"));
        ZoneOffsetTransition spring = rules.nextTransition(Instant.parse("2026-07-01T00:00:00Z"));
        return new ZoneOffsetTransition[]{autumn, spring};
    }

    private static void dstGap() {
        Console.section("7.5 夏令时（一）：gap —— 那段时间根本不存在");

        ZoneOffsetTransition spring = transitions2026()[1];
        LocalDateTime missing = spring.getDateTimeBefore().plusMinutes(30); // 02:30，钟表会直接跳到 03:00

        Console.out("切换瞬间", spring.getInstant());
        Console.out("钟表从", spring.getDateTimeBefore() + " " + spring.getOffsetBefore());
        Console.out("跳到", spring.getDateTimeAfter() + " " + spring.getOffsetAfter());
        Console.out("缺口长度", spring.getDuration());
        Console.out("isGap()", spring.isGap());

        Console.out("不存在的本地时间", missing);
        Console.out("rules.getValidOffsets(它)", SYDNEY.getRules().getValidOffsets(missing));
        Console.out("atZone 的结果", missing.atZone(SYDNEY));

        Console.note(
                "02:30 这个钟面时间在 2026-10-04 当天不存在（直接被跳过）。",
                "java.time 的处理：往后推“缺口大小”，所以 02:30 被解释成 03:30+11:00。",
                "背后的原则是“保持瞬间连续”，宁可改变墙上时间，也不返回一个假的时刻。");

        Check.eq("缺口里没有合法偏移", 0, SYDNEY.getRules().getValidOffsets(missing).size());
        Check.eq("02:30 被推成 03:30", LocalTime.of(3, 30), missing.atZone(SYDNEY).toLocalTime());
        Check.thrown("ofStrict 拒绝 gap", DateTimeException.class,
                () -> ZonedDateTime.ofStrict(missing, ZoneOffset.ofHours(10), SYDNEY));
    }

    private static void dstOverlap() {
        Console.section("7.6 夏令时（二）：overlap —— 那段时间出现了两次");

        ZoneOffsetTransition autumn = transitions2026()[0];
        LocalDateTime ambiguous = autumn.getDateTimeAfter().plusMinutes(30); // 02:30，出现两次

        Console.out("切换瞬间", autumn.getInstant());
        Console.out("钟表从", autumn.getDateTimeBefore() + " " + autumn.getOffsetBefore());
        Console.out("倒回", autumn.getDateTimeAfter() + " " + autumn.getOffsetAfter());
        Console.out("isGap()", autumn.isGap());

        Console.out("有歧义的本地时间", ambiguous);
        Console.out("两种合法偏移", SYDNEY.getRules().getValidOffsets(ambiguous));

        ZonedDateTime early = ambiguous.atZone(SYDNEY);
        ZonedDateTime late = early.withLaterOffsetAtOverlap();
        Console.out("atZone 默认选择的偏移", early.getOffset());
        Console.out("withLaterOffsetAtOverlap()", late);
        Console.out("两者相差", Duration.between(early, late));

        Console.note(
                "02:30 在 2026-04-05 出现了两次：一次 +11:00，一次 +10:00。",
                "atZone 默认取较早的那个偏移；要另一个用 withLaterOffsetAtOverlap()。",
                "这就是“定时任务在夏令时那天跑两次”和“生日祝福发两遍”的根源。");

        Check.eq("有两种合法偏移", 2, SYDNEY.getRules().getValidOffsets(ambiguous).size());
        Check.eq("默认取较早偏移 +11:00", ZoneOffset.ofHours(11), early.getOffset());
        Check.eq("显式取较晚偏移 +10:00", ZoneOffset.ofHours(10), late.getOffset());
        Check.isFalse("两个对象不 equals（偏移不同）", early.equals(late));
        Check.isFalse("它们也不是同一瞬间", early.toInstant().equals(late.toInstant()));
        Check.eq("两个瞬间正好差 1 小时", 1L, Duration.between(early, late).toHours());
    }

    private static void plusDaysVsPlusHours() {
        Console.section("7.7 plusDays 与 plusHours 在夏令时那天的区别");

        ZoneOffsetTransition autumn = transitions2026()[0];
        LocalDate dstDay = autumn.getDateTimeBefore().toLocalDate();

        ZonedDateTime noon = dstDay.minusDays(1).atTime(12, 0).atZone(SYDNEY);
        ZonedDateTime byDays = noon.plusDays(1);
        ZonedDateTime byHours = noon.plusHours(24);

        Console.out("起点", noon);
        Console.out("plusDays(1)", byDays);
        Console.out("plusHours(24)", byHours);
        Console.out("plusDays(1) 实际经过", Duration.between(noon, byDays).toHours() + " 小时");
        Console.out("plusHours(24) 实际经过", Duration.between(noon, byHours).toHours() + " 小时");

        Console.note(
                "plusDays(1) 保持“墙上时间不变”（还是 12:00），所以实际过了 25 小时；",
                "plusHours(24) 保持“物理时长不变”（正好 24 小时），所以钟面变成 11:00。",
                "要“同一时刻的明天”用 plusDays；要“24 小时后”用 plusHours + Duration。");

        Check.eq("plusDays 实际过了 25 小时", 25L, Duration.between(noon, byDays).toHours());
        Check.eq("plusHours 实际过了 24 小时", 24L, Duration.between(noon, byHours).toHours());
        Check.eq("plusDays 保持 12:00", LocalTime.of(12, 0), byDays.toLocalTime());
        Check.eq("plusHours 变成 11:00", LocalTime.of(11, 0), byHours.toLocalTime());
    }

    private static void zoneRules() {
        Console.section("7.8 ZoneRules：把时区的历史规则拿出来看");

        ZoneRules rules = SYDNEY.getRules();
        Console.out("标准偏移", rules.getStandardOffset(Instant.parse("2026-06-01T00:00:00Z")));
        Console.out("2026-01-01 是否夏令时", rules.isDaylightSavings(Instant.parse("2026-01-01T00:00:00Z")));
        Console.out("2026-06-01 是否夏令时", rules.isDaylightSavings(Instant.parse("2026-06-01T00:00:00Z")));

        List<String[]> rows = new ArrayList<>();
        Instant cursor = Instant.parse("2025-12-01T00:00:00Z");
        for (int i = 0; i < 8; i++) {
            ZoneOffsetTransition t = rules.nextTransition(cursor);
            if (t == null) {
                break;
            }
            int year = t.getInstant().atZone(SYDNEY).getYear();
            if (year > 2026) {
                break;
            }
            if (year == 2026) {
                rows.add(new String[]{
                        t.getInstant().toString(),
                        t.getDateTimeBefore() + " " + t.getOffsetBefore(),
                        t.getDateTimeAfter() + " " + t.getOffsetAfter(),
                        t.isGap() ? "前拨（gap）" : "回拨（overlap）",
                        t.getDuration().toString()
                });
            }
            cursor = t.getInstant();
        }
        Console.table(new String[]{"瞬间", "切换前", "切换后", "类型", "时长"}, rows);
        Console.note("回拨那行的时长是 PT-1H：偏移从 +11 退回 +10，规则“倒退”了一小时。");

        Console.note(
                "ZoneRules 是 ZoneId 背后真正的数据：一堆“在某个瞬间偏移从 A 变成 B”的记录。",
                "它来自 JVM 内置的 tzdata，会随 JDK 更新 —— 所以时区规则是会变的，不要自己写死偏移。",
                "注意：getTransitions() 只返回“历史记录”，未来的切换由最后一组规则推算，",
                "所以查未来某年的切换要用 nextTransition() 逐条往前推（本例就是这么做的）。");

        Check.isTrue("南半球 1 月是夏令时", rules.isDaylightSavings(Instant.parse("2026-01-01T00:00:00Z")));
        Check.isFalse("南半球 6 月不是夏令时", rules.isDaylightSavings(Instant.parse("2026-06-01T00:00:00Z")));
    }

    private static void offsetTypes() {
        Console.section("7.9 OffsetDateTime / OffsetTime：只有偏移，没有时区");

        OffsetDateTime odt = OffsetDateTime.of(2024, 3, 31, 12, 0, 0, 0, ZoneOffset.ofHours(8));
        Console.out("OffsetDateTime", odt);
        Console.out("toZonedDateTime()", odt.toZonedDateTime());
        Console.out("atZoneSameInstant(悉尼)", odt.atZoneSameInstant(SYDNEY));
        Console.out("withOffsetSameInstant(UTC)", odt.withOffsetSameInstant(ZoneOffset.UTC));

        OffsetTime ot = OffsetTime.of(LocalTime.of(9, 0), ZoneOffset.ofHours(8));
        Console.out("OffsetTime", ot);
        Console.out("atDate(2024-03-31)", ot.atDate(LocalDate.of(2024, 3, 31)));

        Console.table(
                new String[]{"类型", "带时区规则吗", "典型场景"},
                List.of(
                        new String[]{"ZonedDateTime", "带（知道夏令时）", "面向用户的展示与换算"},
                        new String[]{"OffsetDateTime", "不带（只有一个偏移）", "JDBC TIMESTAMPTZ、RFC 3339 接口"},
                        new String[]{"OffsetTime", "不带", "跨时区的营业时间"}
                ));

        Console.note(
                "toZonedDateTime() 得到的时区是 \"+08:00\" 本身，不是 Asia/Shanghai —— ",
                "因为一个偏移无法反推出是哪个地区（+08:00 还可能是新加坡、珀斯、巴厘岛）。");
        Console.warn("要地区时区，必须显式 atZoneSameInstant(ZoneId.of(\"Asia/Shanghai\"))。");

        Check.eq("toZonedDateTime 的 zone 是偏移", ZoneId.of("+08:00"), odt.toZonedDateTime().getZone());
        Check.eq("换时区后瞬间不变", odt.toInstant(), odt.atZoneSameInstant(SYDNEY).toInstant());
        Check.eq("换偏移后墙上时间变了", LocalTime.of(4, 0), odt.withOffsetSameInstant(ZoneOffset.UTC).toLocalTime());
    }

    private static void equality() {
        Console.section("7.10 equals / isEqual / withZoneSameInstant：三种“相同”");

        ZonedDateTime utc = ZonedDateTime.of(2024, 1, 1, 0, 0, 0, 0, ZoneId.of("UTC"));
        ZonedDateTime shanghai = utc.withZoneSameInstant(SHANGHAI);
        ZonedDateTime sameLocal = utc.withZoneSameLocal(SHANGHAI);

        Console.out("utc", utc);
        Console.out("withZoneSameInstant", shanghai);
        Console.out("withZoneSameLocal", sameLocal);
        Console.blank();
        Console.out("utc.equals(shanghai)", utc.equals(shanghai));
        Console.out("utc.isEqual(shanghai)", utc.isEqual(shanghai));
        Console.out("utc.compareTo(shanghai)", utc.compareTo(shanghai));
        Console.out("utc.toInstant().equals(...)", utc.toInstant().equals(shanghai.toInstant()));
        Console.blank();
        Console.out("sameLocal 的瞬间", sameLocal.toInstant());

        Console.note(
                "equals      要求“瞬间 + 墙上时间 + 时区”全部相同 → 同一个宇宙时刻换个时区就不 equals；",
                "isEqual     只比较瞬间（等价于 toInstant().equals()）；",
                "compareTo   先比瞬间，再比墙上时间，最后比时区 ID；",
                "所以 ZonedDateTime 放进 HashSet 和放进 TreeSet，行为可能不一致。");

        Check.isFalse("equals 为 false", utc.equals(shanghai));
        Check.isTrue("isEqual 为 true", utc.isEqual(shanghai));
        Check.isTrue("compareTo 不为 0", utc.compareTo(shanghai) != 0);
        Check.isFalse("sameLocal 是另一个瞬间", sameLocal.toInstant().equals(utc.toInstant()));
    }

    private static void summary() {
        Console.blank();
        Console.point("Instant 存库/传输；ZonedDateTime 展示/换算；LocalDateTime 只是“钟面”。");
        Console.point("偏移 ≠ 时区：+08:00 是固定偏移，Asia/Shanghai 才有规则和历史。");
        Console.point("夏令时制造 gap（不存在）和 overlap（出现两次），必须显式处理。");
        Console.point("plusDays 保墙上时间，plusHours 保物理时长 —— 写错就是线上 bug。");
        Console.point("永远用 ZoneId.of(...)，它会拒绝无效 ID；TimeZone.getTimeZone 会静默返回 GMT。");
    }
}
