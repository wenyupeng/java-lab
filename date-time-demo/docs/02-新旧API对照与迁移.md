# 02 · 新旧 API 对照与迁移

> 旧代码里满天飞的 `Date` / `Calendar`，怎么一步步换成 `java.time`，且不出事故。

## 1. 总览：谁替代了谁

| 旧（Java 8 之前） | 新（java.time） | 说明 |
|---|---|---|
| `java.util.Date` | `Instant` | 都是"时刻"，但 Date 可变、只有毫秒 |
| `java.util.Calendar` | `ZonedDateTime` / `LocalDateTime` | Calendar 是"字段容器"，新 API 按维度拆开 |
| `java.util.GregorianCalendar` | `LocalDate`（+ `Chronology`） | 公历是默认实现，不用再显式指定 |
| `java.sql.Date` | `LocalDate` | 只有日期 |
| `java.sql.Time` | `LocalTime` | 只有时间 |
| `java.sql.Timestamp` | `LocalDateTime`（或 `Instant`） | 纳秒精度，但语义仍是"钟面" |
| `java.util.TimeZone` | `ZoneId` / `ZoneOffset` | 时区 ID + 规则 |
| `java.text.SimpleDateFormat` | `DateTimeFormatter` | 不可变、线程安全 |
| `java.text.DateFormat` | `DateTimeFormatter.ofLocalizedXxx` | 按 Locale 的惯例格式化 |
| `java.util.Locale` | 不变 | 仍然用于本地化 |
| `System.currentTimeMillis()` | `Instant.now()` / `Clock.millis()` | 后者可测试 |
| `System.nanoTime()` | 不变 | 仍用于测耗时 |

---

## 2. 方法级对照

### 2.1 `java.util.Date` → `Instant`

| 旧写法 | 新写法 |
|---|---|
| `new Date()` | `Instant.now()` |
| `new Date(millis)` | `Instant.ofEpochMilli(millis)` |
| `date.getTime()` | `instant.toEpochMilli()` |
| `date.before(other)` | `i1.isBefore(i2)` |
| `date.after(other)` | `i1.isAfter(i2)` |
| `date.compareTo(other)` | `i1.compareTo(i2)` |
| `new Date(y - 1900, m - 1, d)` | `LocalDate.of(y, m, d)` |
| `date.getYear() + 1900` | `ld.getYear()` |
| `date.getMonth() + 1` | `ld.getMonthValue()` |
| `date.getDate()` | `ld.getDayOfMonth()` |
| `date.getDay()`（0=周日） | `ld.getDayOfWeek()`（枚举） |
| `new Date(date.getTime() + 86400000L)` | `ld.plusDays(1)` |

⚠️ 最后一行是重灾区：加"一天"用 `plusDays`，不要加 86400000 毫秒（夏令时那天会错）。

### 2.2 `Calendar` → `LocalDate` / `ZonedDateTime`

| 旧写法 | 新写法 |
|---|---|
| `Calendar.getInstance()` | `ZonedDateTime.now()` 或 `LocalDateTime.now()` |
| `cal.get(Calendar.YEAR)` | `ld.getYear()` |
| `cal.get(Calendar.MONTH)`（0 基） | `ld.getMonthValue()`（1 基） |
| `cal.get(Calendar.DAY_OF_MONTH)` | `ld.getDayOfMonth()` |
| `cal.get(Calendar.DAY_OF_WEEK)`（1=周日） | `ld.getDayOfWeek()`（1=周一） |
| `cal.set(2024, Calendar.MARCH, 31)` | `LocalDate.of(2024, 3, 31)` |
| `cal.add(Calendar.DAY_OF_MONTH, n)` | `ld.plusDays(n)` |
| `cal.add(Calendar.MONTH, n)` | `ld.plusMonths(n)` |
| `cal.roll(Calendar.DAY_OF_MONTH, n)` | 无直接等价；用 `withDayOfMonth` 配合取模 |
| `cal.getActualMaximum(DAY_OF_MONTH)` | `ld.lengthOfMonth()` |
| `cal.getTimeInMillis()` | `ld.atStartOfDay(zone).toInstant().toEpochMilli()` |
| `cal.setTimeInMillis(ms)` | `Instant.ofEpochMilli(ms).atZone(zone)` |
| `cal.setLenient(false)` | 不需要：`LocalDate.of` 直接抛 `DateTimeException` |
| `cal.getTimeZone()` | `zdt.getZone()` |
| `new GregorianCalendar(y, m, d)` | `LocalDate.of(y, m + 1, d)` ⚠️ 月份要 +1 |

### 2.3 `SimpleDateFormat` → `DateTimeFormatter`

| 旧写法 | 新写法 |
|---|---|
| `new SimpleDateFormat("yyyy-MM-dd")` | `DateTimeFormatter.ofPattern("uuuu-MM-dd")` |
| `sdf.format(date)` | `fmt.format(localDate)` |
| `sdf.parse(str)` | `LocalDate.parse(str, fmt)` |
| `sdf.setLenient(false)` | `fmt.withResolverStyle(ResolverStyle.STRICT)` |
| `sdf.setTimeZone(tz)` | `fmt.withZone(zoneId)` |
| `DateFormat.getDateInstance(FULL, locale)` | `DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)` |
| `new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX")` | `DateTimeFormatter.ISO_OFFSET_DATE_TIME` |

**pattern 需要改写的字母：**

| 旧 | 新 | 说明 |
|---|---|---|
| `yyyy` | `uuuu` | `yyyy` 是 year-of-era，STRICT 下需要 era 字段 |
| `YYYY` | `uuuu`（或 `IsoFields.WEEK_BASED_YEAR`） | `Y` 是周历年，几乎总是错误用法 |
| `SSS` | `SSS` 或 `nnnnnnnnn` | 新 API 支持纳秒 |
| `Z` | `XXX` / `xx` | `Z` 能输出 `+0800`，`XXX` 输出 `+08:00` |
| `z` | `VV`（时区 ID）/ `z`（简称） | `VV` 输出 `Asia/Shanghai` |
| `DD` | `DD` | 一年中的第几天（大写 D） |
| — | `n` / `N` | 纳秒 |
| — | `VV` / `v` | 时区 ID / 通用时区名 |

### 2.4 `TimeZone` → `ZoneId`

| 旧写法 | 新写法 |
|---|---|
| `TimeZone.getDefault()` | `ZoneId.systemDefault()` |
| `TimeZone.getTimeZone("Asia/Shanghai")` | `ZoneId.of("Asia/Shanghai")` |
| `TimeZone.getTimeZone("拼错了")` → 静默返回 GMT | `ZoneId.of("拼错了")` → 抛 `ZoneRulesException` ✅ |
| `tz.getOffset(millis)` | `zone.getRules().getOffset(instant)` |
| `tz.getRawOffset()` | `zone.getRules().getStandardOffset(instant)` |
| `tz.useDaylightTime()` | `!zone.getRules().getTransitionRules().isEmpty()` |
| `TimeZone.getAvailableIDs()` | `ZoneId.getAvailableZoneIds()` |

### 2.5 `java.sql.*` → `java.time`（JDBC 4.2+）

| SQL 类型 | 旧 | 新 |
|---|---|---|
| `DATE` | `java.sql.Date` | `LocalDate`（`setObject` / `getObject(1, LocalDate.class)`） |
| `TIME` | `java.sql.Time` | `LocalTime` |
| `TIMESTAMP` | `java.sql.Timestamp` | `LocalDateTime` |
| `TIMESTAMP WITH TIME ZONE` | 无 | `OffsetDateTime` |

---

## 3. 迁移七步

**第 1 步：划边界。**
先找出"时间进出系统"的地方：DAO、HTTP 接口、消息、定时任务、日志。
这些地方是必须转换的边界，内部一律用 `java.time`。

**第 2 步：改领域模型。**
实体/DTO 的字段类型换成 `Instant` / `LocalDate` / `LocalDateTime`，**不要**保留 `Date` 字段。
一旦保留，转换代码会像藤蔓一样蔓延。

**第 3 步：写一层适配。**
只在边界写转换（见第 5 节），并集中到一个工具类，不要散落各处。

**第 4 步：统一格式化。**
对外 ISO-8601，对内 `DateTimeFormatter` 常量。删掉所有 `SimpleDateFormat`。

**第 5 步：显式时区。**
配置里定义 `app.timezone=Asia/Shanghai`，注入成 `ZoneId` 常量；
容器设 `TZ=UTC`，业务代码绝不依赖 `systemDefault()`。

**第 6 步：补边界测试。**
2 月 29 日、12 月 31 日 23:59、夏令时切换日、闰年、跨年周。

**第 7 步：加禁止规则。**
用 Checkstyle 的 `IllegalInstantiation` / ArchUnit / 自定义 lint，禁止新代码出现
`java.util.Date`、`Calendar`、`SimpleDateFormat`。否则半年后又长回来。

---

## 4. 迁移时的八个坑

1. **月份少加 1**：`Calendar.MONTH` 是 0 基，迁移时忘了 `+1`，整个系统差一个月。
2. **`Date → LocalDateTime` 没给时区**：结果依赖服务器时区，本地测试永远发现不了。
3. **`SimpleDateFormat` 的 `yyyy` 直接照抄**：配上 STRICT 就解析失败；应该是 `uuuu`。
4. **`new Timestamp(millis)` 当 `LocalDateTime`**：`Timestamp` 的 `toString()` 用默认时区，
   和 `toLocalDateTime()` 的结果在不同机器上不一样。
5. **`equals` 语义变了**：`Date.equals` 比毫秒即可；`ZonedDateTime.equals` 还比时区和钟面。
   原本能去重的集合，迁移后可能变成两条。
6. **JSON 序列化变了**：Jackson 需要 `JavaTimeModule`，并关掉 `WRITE_DATES_AS_TIMESTAMPS`，
   否则 `Instant` 会序列化成 `1699999999.123` 这样的浮点数。
7. **JPA 注解没更新**：`@Temporal(TemporalType.DATE)` 只能用在 `Date/Calendar` 上，
   换成 `LocalDate` 后要去掉。
8. **测试里的"当前时间"**：迁移后更容易写死 `LocalDate.now()`，
   导致测试在跨年/跨月时随机失败。用 `Clock.fixed(...)`。

---

## 5. 适配层参考实现

```java
public final class TimeAdapters {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private TimeAdapters() {}

    // ---------- 旧 -> 新 ----------

    public static Instant toInstant(Date date) {
        return date == null ? null : date.toInstant();
    }

    public static LocalDateTime toLocalDateTime(Date date) {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZONE);
    }

    public static LocalDate toLocalDate(java.sql.Date date) {
        return date == null ? null : date.toLocalDate();
    }

    // ---------- 新 -> 旧（只在必须时使用） ----------

    public static Date toDate(Instant instant) {
        return instant == null ? null : Date.from(instant);
    }

    public static java.sql.Date toSqlDate(LocalDate date) {
        return date == null ? null : java.sql.Date.valueOf(date);
    }

    public static java.sql.Timestamp toTimestamp(LocalDateTime dateTime) {
        return dateTime == null ? null : java.sql.Timestamp.valueOf(dateTime);
    }
}
```

> 注意：`ZoneId` 必须是常量，不能每次 `systemDefault()`。

---

## 6. 迁移后的代码长什么样

**迁移前：**

```java
Calendar cal = Calendar.getInstance();
cal.add(Calendar.DAY_OF_MONTH, -7);
cal.set(Calendar.HOUR_OF_DAY, 0);
cal.set(Calendar.MINUTE, 0);
cal.set(Calendar.SECOND, 0);
Date from = cal.getTime();

SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
String text = sdf.format(from);
```

**迁移后：**

```java
LocalDate from = LocalDate.now(clock).minusDays(7);
String text = from.format(DateTimeFormatter.ISO_LOCAL_DATE);
```

行数少了一半，而且：不可变、线程安全、无时区歧义、月末/闰年都正确。
