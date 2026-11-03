# 05 · API 全景：每个相关类都在这儿

> 覆盖程度：**✔ 演示** = 有可运行代码和断言；**○ 提及** = 只在讲解/对照表里出现，了解即可。

## java.util —— 旧 API 的大本营

| 类 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `Date` | 时刻，内部只有一个 `long` 毫秒；可变 | 1 | ✔ |
| `Calendar` | 抽象日历，字段容器；0 基月份、可变、非线程安全 | 2 | ✔ |
| `GregorianCalendar` | 公历实现，含 1582 年儒略/格里高利切换 | 2 | ✔ |
| `TimeZone` | 旧时区类；无效 ID 会静默返回 GMT | 2、7 | ✔ |
| `SimpleTimeZone` | 手工指定偏移+夏令时规则的时区，几乎不用 | — | ○ |
| `Locale` | 语言/地区，决定格式化的本地化结果 | 3、11 | ✔ |
| `TimeUnit` | 并发包的时间单位枚举（`SECONDS`/`MILLIS`…） | — | ○ |

## java.text —— 旧格式化

| 类 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `DateFormat` | 抽象格式化器，按 Locale 惯例输出 | 3 | ✔ |
| `SimpleDateFormat` | 按 pattern 格式化/解析；**非线程安全** | 3 | ✔ |
| `DateFormatSymbols` | 月份名、星期名、AM/PM 的本地化符号表 | — | ○ |
| `ParsePosition` | 记录解析到了第几个字符，用于严格校验 | 3 | ○ |
| `ParseException` | 解析失败异常（受检） | 3 | ✔ |

## java.sql —— 数据库边界

| 类 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `java.sql.Date` | 只有日期，时间字段被禁用（`getHours()` 抛异常） | 4 | ✔ |
| `java.sql.Time` | 只有时间，日期固定 1970-01-01 | 4 | ✔ |
| `java.sql.Timestamp` | 纳秒精度；`getTime()` 会截断到毫秒 | 4 | ✔ |

## java.time —— 核心（8 个类扛起 95% 的场景）

| 类 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `Instant` | 时间轴上的点；只认固定长度单位 | 5 | ✔ |
| `Clock` | 可注入的"现在"，用于测试 | 5 | ✔ |
| `LocalDate` | 只有年月日，无时区，不可变 | 6 | ✔ |
| `LocalTime` | 只有时分秒纳秒，无时区无日期 | 6 | ✔ |
| `LocalDateTime` | 日期+时间，**仍然没有时区** | 6 | ✔ |
| `ZonedDateTime` | 瞬间 + 时区规则，知道夏令时 | 7 | ✔ |
| `OffsetDateTime` | 瞬间 + 固定偏移（JDBC / RFC 3339 常用） | 7 | ✔ |
| `OffsetTime` | 时间 + 固定偏移 | 7 | ✔ |
| `ZoneId` | 时区 ID；`of()` 会拒绝无效 ID | 7 | ✔ |
| `ZoneOffset` | 纯偏移，范围 ±18:00 | 7 | ✔ |
| `Duration` | 物理时长（秒+纳秒） | 9 | ✔ |
| `Period` | 日历跨度（年+月+日） | 9 | ✔ |
| `Year` | 只有年份 | 8 | ✔ |
| `YearMonth` | 年月（账期神器） | 8 | ✔ |
| `MonthDay` | 月日（周年日神器） | 8 | ✔ |
| `DayOfWeek` | 星期枚举，1=周一 | 8 | ✔ |
| `Month` | 月份枚举，1=一月 | 8 | ✔ |
| `DateTimeException` | 所有日期时间异常的父类（非受检） | 6、8 | ✔ |

## java.time.temporal —— 元模型层

| 类/接口 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `Temporal` | "可读写字段并支持加减"的接口 | 10 | ✔ |
| `TemporalAccessor` | "只读字段"的接口（解析结果就是它） | 10 | ✔ |
| `TemporalAdjuster` | 函数式接口：把日期调整成另一个日期 | 10 | ✔ |
| `TemporalAdjusters` | 官方调节器集合（12 个常用） | 10 | ✔ |
| `TemporalAmount` | `Period`/`Duration` 的父接口 | 9 | ○ |
| `TemporalField` | 字段接口（`ChronoField`/`IsoFields` 实现它） | 10 | ○ |
| `TemporalUnit` | 单位接口（`ChronoUnit` 实现它） | 10 | ○ |
| `ChronoField` | 标准字段枚举：年/月/日/时/分/秒… | 10 | ✔ |
| `ChronoUnit` | 标准单位枚举：纳秒…纪元 | 3、5、9、10 | ✔ |
| `ValueRange` | 字段的合法取值范围 | 10 | ✔ |
| `WeekFields` | 周规则（一周从周几开始、几天算第一周） | 10 | ✔ |
| `IsoFields` | ISO 季度 / 周历年字段 | 10 | ✔ |
| `JulianFields` | 儒略日、简化儒略日、Rata Die | 10 | ✔ |
| `TemporalQueries` | 预置查询：zone/offset/precision/chronology | 10 | ✔ |
| `TemporalQuery` | 查询接口（`query()` 的参数类型） | 10 | ○ |

## java.time.format —— 格式化与解析

| 类 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `DateTimeFormatter` | 不可变、线程安全的格式化器 | 3、11 | ✔ |
| `DateTimeFormatterBuilder` | 拼接可选段、默认值、小数位 | 11 | ✔ |
| `FormatStyle` | `FULL`/`LONG`/`MEDIUM`/`SHORT` 本地化样式 | 3、11 | ✔ |
| `ResolverStyle` | `STRICT`/`SMART`/`LENIENT` 解析策略 | 11 | ✔ |
| `TextStyle` | 星期/月份的文字样式（全称/简称/窄称） | 8、11 | ✔ |
| `DecimalStyle` | 数字字符集（阿拉伯-印度数字等） | 11 | ✔ |
| `DateTimeParseException` | 解析失败异常（非受检） | 11 | ✔ |

## java.time.chrono —— 非 ISO 日历

| 类 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `Chronology` | 日历系统抽象；`of("Japanese")` 取实现 | 12 | ✔ |
| `IsoChronology` | 默认的 ISO 日历 | 12 | ✔ |
| `JapaneseChronology` / `JapaneseDate` / `JapaneseEra` | 日本年号历（令和/平成…） | 12 | ✔ |
| `MinguoChronology` / `MinguoDate` | 民国历（年 = ISO − 1911） | 12 | ✔ |
| `ThaiBuddhistChronology` / `ThaiBuddhistDate` | 佛历（年 = ISO + 543） | 12 | ✔ |
| `HijrahChronology` / `HijrahDate` | 伊斯兰历（umalqura 变体） | 12 | ✔ |
| `ChronoLocalDate` | 非 ISO 日历日期的接口 | 12 | ✔ |
| `ChronoLocalDateTime` | 非 ISO 日历日期时间接口 | — | ○ |
| `ChronoZonedDateTime` | 非 ISO 带时区日期时间接口 | — | ○ |
| `ChronoPeriod` | `Period` 的父接口（`Period` 实现它） | — | ○ |
| `Era` | 纪元接口（`JapaneseEra` 实现它） | 12 | ○ |

## java.time.zone —— 时区规则

| 类 | 一句话 | 章节 | 覆盖 |
|---|---|---|---|
| `ZoneRules` | 偏移+切换记录；`getOffset`/`nextTransition` | 7 | ✔ |
| `ZoneOffsetTransition` | 一次切换（gap 或 overlap），带前后偏移 | 7 | ✔ |
| `ZoneOffsetTransitionRule` | "每年 3 月最后一个周日"这种规则 | 7 | ○ |
| `ZoneRulesProvider` | SPI：提供自定义时区数据（如从 tzdata 文件加载） | 7 | ○ |
| `ZoneRulesException` | 时区 ID 无效时抛出 | 7 | ✔ |

---

## 只记 8 个类也能干活

```
Instant           存时刻
LocalDate         存日期
LocalDateTime     存钟面（记得配 ZoneId）
ZonedDateTime     展示/换算
ZoneId            时区
Duration          时长
Period            跨度
DateTimeFormatter 格式化
```

## 新代码里不应该再出现的类

`Date`、`Calendar`、`GregorianCalendar`、`TimeZone`、`SimpleDateFormat`、`DateFormat`、
`java.sql.Date/Time/Timestamp`（除非在 DAO 边界）。

迁移方法见 [`02-新旧API对照与迁移.md`](02-新旧API对照与迁移.md)。

---

## 统计

- 上面共列出 **76** 个类型（类 + 枚举 + 接口），其中 **58 个有可运行演示**。
- Demo 共 **14 章、262 条断言**，全部通过才返回退出码 0。
