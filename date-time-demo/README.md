# Java 日期时间 API 完全指南（可运行 Demo）

> 14 章 · 76 个相关类型（58 个有可运行演示）· 262 条断言 · 零第三方依赖 · 离线可跑

这不是一份“API 文档翻译”。每一章都是一个可以直接运行的 Java 程序：
输出里带中文讲解，每个结论后面跟一条断言，**你亲眼看到它成立**，而不是背下来。

```
     [OK] 上海是 20:00                       ->  20:00
     [OK] 悉尼是 23:00                       ->  23:00
     [OK] 三个对象指向同一瞬间               ->  2024-03-31T12:00:00Z
```

---

## 1. 30 秒跑起来

只需要 **JDK 17+**（代码按 17 的语法写，在 JDK 21 上验证通过），不需要 Maven、不需要联网。

```powershell
cd date-time-demo

.\run.ps1          # 运行全部 14 章（约 1800 行输出）
.\run.ps1 7        # 只运行第 7 章（时区与夏令时，最值得先看）
.\run.ps1 list     # 列出所有章节
.\run.ps1 -Clean   # 清掉 target 重新编译
```

`cmd` 用户用 `run.cmd 7`（同样参数）。

> 如果 PowerShell 提示“禁止运行脚本”，用下面任一方式：
> `powershell -ExecutionPolicy Bypass -File .\run.ps1 7`，或直接把 `.\run.cmd 7` 当成默认入口。
> 想永久放开（仅当前用户）：`Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`。

也可以走 Maven（用于 IDE 导入，或打包成 jar）：

```bash
mvn -o compile            # 编译
mvn -o package            # 打出 target/date-time-demo.jar
java -jar target/date-time-demo.jar 7
```

---

## 2. 先记住这张图，比背 API 有用

```
              ① 时间轴（没有时区，只有“过了多久”）
    ────────────────────●───────────────────────────────▶
                        │  Instant           2024-03-31T04:00:00Z
                        │
                        │  instant.atZone(zone)          ↓
                        ▼
              ② 瞬间 + 时区规则
                        │  ZonedDateTime     2024-03-31T12:00+08:00[Asia/Shanghai]
                        │
                        │  zdt.toLocalDateTime()         ↓
                        ▼
              ③ 钟面（不知道自己属于哪个时区）
                        │  LocalDateTime     2024-03-31T12:00
                        │
                        │  toLocalDate() / toLocalTime() ↓
                        ▼
                  LocalDate 2024-03-31        LocalTime 12:00
```

**三个问题，决定你该用哪个类型：**

| 你在描述什么 | 用哪个 | 例子 |
|---|---|---|
| “何时发生的”（绝对时刻） | `Instant` | 订单创建时间、日志时间戳 |
| “用户当地几点”（钟面） | `LocalDateTime` + 时区 | 预约 3 月 31 日 14:00 |
| “哪一天”（纯日历） | `LocalDate` | 生日、账单日、合同日期 |
| “每天几点”（纯时间） | `LocalTime` | 09:00 开门、22:30 打烊 |
| “多久”（物理时长） | `Duration` | 缓存 30 分钟、请求超时 3 秒 |
| “几个月零几天”（日历跨度） | `Period` | 保修 2 年、试用期 3 个月 |

> 一句话：`LocalDateTime` 单独存在时，缺的正是那个 `ZoneId`。这是所有日期 bug 的总根源。

---

## 3. 章节目录

| # | 章节 | 你会学到 |
|---|---|---|
| 1 | `java.util.Date` | 它只是一个 long；`toString()` 为什么"会变"；可变的 Map key 事故 |
| 2 | `Calendar` / `GregorianCalendar` | 0 基月份、`add` vs `roll`、lenient 陷阱、1582 年消失的 10 天 |
| 3 | `SimpleDateFormat` / `DateFormat` | 模式字母、宽松解析、`YYYY` 跨年 bug、并发下亲手复现数据错乱 |
| 4 | `java.sql.Date/Time/Timestamp` | 三种"假日期"、纳秒截断、`equals` 不对称、JDBC 4.2 正确姿势 |
| 5 | `Instant` / `Clock` | 时间轴模型、epoch 换算、为什么 `Instant` 不认识"月"、可注入的时钟 |
| 6 | `LocalDate/Time/DateTime` | 不可变、1 基字段、月末钳制（1-31 + 1 月 = 2-29） |
| 7 | `ZoneId` / `ZonedDateTime` | 偏移 vs 时区、**gap 与 overlap 现场演示**、`plusDays` vs `plusHours` |
| 8 | `Year/YearMonth/MonthDay/DayOfWeek/Month` | 部分日期、`isValidYear`、新旧索引对照表 |
| 9 | `Duration` / `Period` / `ChronoUnit` | 物理时长 vs 日历跨度、截断、跨午夜负时长 |
| 10 | `java.time.temporal` | `ChronoField/Unit`、`ValueRange`、12 个 `TemporalAdjusters`、`WeekFields`、`IsoFields` |
| 11 | `DateTimeFormatter` | 预定义格式、`STRICT + uuuu`、Builder 拼可选字段、线程安全验证 |
| 12 | `java.time.chrono` | 令和几年、民国/佛历/伊斯兰历、`Chronology` 互转 |
| 13 | 转换矩阵 | 25 条互转代码 + 往返验证，Date / Instant / SQL / Calendar / 字符串 |
| 14 | 17 个真实坑 | 上线前自查清单，5 个坑现场跑给你看 |

每一章都能单独运行：`.\run.ps1 <章号>`。

---

## 4. 三条学习路线

### 路线 A：3 小时速通（先建立直觉）

```
第 7 章（时区与夏令时） → 第 5、6 章（Instant / Local*） → 第 13 章（转换矩阵） → 第 14 章（坑清单）
```

跳过 `Date`/`Calendar` 的细节，先搞懂现代 API 的心智模型，再回头看旧 API 为什么被淘汰。

### 路线 B：3 天系统学（推荐）

| 天 | 章节 | 配合练习 |
|---|---|---|
| 第 1 天 | 1 → 2 → 3 → 4 | `docs/04-练习题.md` 第 1 组：旧 API 迁移 |
| 第 2 天 | 5 → 6 → 7 → 8 → 9 | 第 2 组：时区与日期计算 |
| 第 3 天 | 10 → 11 → 12 → 13 → 14 | 第 3 组：格式化与综合场景 |

每天看完一章，**改一个数字再跑一遍**——比如把 `Australia/Sydney` 换成 `America/New_York`，
观察哪些输出变了、哪些没变。这是最快建立直觉的方法。

### 路线 C：面试/救火前 1 小时

```
第 14 章（清单）→ 第 7 章（DST 两段）→ 第 9 章（Duration vs Period）→ 第 11 章（uuuu）
```

---

## 5. 十个必须记住的结论

1. **`Date` 不是日期**，它是 epoch 毫秒的包装；`toString()` 用默认时区，所以看起来"会变"。
2. **`Calendar.MONTH` 从 0 开始，`DayOfWeek` 从周一=1 开始**；两者索引规则完全相反。
3. **`SimpleDateFormat` 不是线程安全的**，共享实例会静默返回错误结果（第 3 章能复现 2 万次错误）。
4. **`YYYY` 是周历年**，元旦前后会把日期算到隔壁年份；要年份请用 `yyyy`，在 `java.time` 里是 `uuuu`。
5. **`Instant` 只认固定长度单位**，问它"一个月后"会抛 `UnsupportedTemporalTypeException`。
6. **偏移 ≠ 时区**：`+08:00` 是死的，`Asia/Shanghai` 才有规则和历史。
7. **夏令时会产生 gap（不存在的时间）和 overlap（出现两次的时间）**，`atZone` 默认取较早偏移。
8. **`plusDays` 保钟面，`plusHours(24)` 保物理时长**，在 DST 当天结果差 1 小时。
9. **`Period.between` 先把月加满再补天**，月末会被钳制，所以 `1-31 → 3-01` 是 `P1M1D`。
10. **任何转换都必须显式给时区**，API 永远不会替你猜。

---

## 6. 可以直接抄进团队规范的约定

```java
// ✅ 存库 / 传输：时刻用 Instant，日历日用 LocalDate
private Instant createdAt;
private LocalDate birthday;

// ✅ "现在"从 Clock 注入，不要直接 now()
public OrderService(Clock clock) { this.clock = clock; }
LocalDate today = LocalDate.now(clock);

// ✅ 时区永远是常量，且显式传给每一次转换
public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

// ✅ 格式化器做成常量（不可变、线程安全）
private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");

// ✅ 对外解析一律严格
DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

// ❌ 禁止：new Date(y, m, d)、Calendar.MONTH 直接使用、共享 SimpleDateFormat、
//          LocalDateTime 直接存库、把 +08:00 写死在代码里、用 86400000 表示"一天"
```

---

## 7. 目录结构

```
date-time-demo/
├── README.md                    ← 你正在看的这份
├── run.ps1 / run.cmd            ← 一键编译 + 运行
├── pom.xml                      ← 可选，供 IDE 导入 / 打包
├── docs/
│   ├── 01-时间模型.md            ← 三层模型的深入讲解 + 决策树
│   ├── 02-新旧API对照与迁移.md    ← Date/Calendar → java.time 全量对照 + 迁移步骤
│   ├── 03-速查表.md              ← 一页纸 cheat sheet
│   ├── 04-练习题.md              ← 20 道练习 + 参考答案
│   └── 05-API全景.md             ← 每个相关类的一句话说明 + 对应章节
└── src/main/java/com/learn/datetime/
    ├── Main.java                 ← 章节调度器
    ├── support/                  ← Console（对齐输出）/ Check（轻量断言）
    └── ch01_date … ch14_pitfalls ← 14 个章节，每个都可单独运行
```

---

## 8. 它为什么这样写

- **没有 JUnit**：整个工程零第三方依赖，`javac` 就能编，离线也能跑。`support/Check.java` 只做了断言+统计。
- **每条结论都有断言**：`Check.eq(...)` 会把实际值打印出来。断言全过时最后一行是 `ALL PASS`，任何一个不过都会列出原因并以退出码 1 结束——你改代码改坏了会立刻发现。
- **时区都是显式传入的**：除了第 1、2、3 章刻意演示"默认时区"的地方，所有断言都用固定的 `ZoneId`，所以换台机器结果也一样（第 7 章的 DST 用例是从 `ZoneRules` 动态查出来的，JDK 升级 tzdata 也不会失效）。
- **输出是给人读的**：`Console` 做了东亚宽字符对齐，所以中文表格在等宽终端里不会错位。

---

## 9. 常见问题

**Q：中文显示成乱码？**
A：`run.cmd` 已经 `chcp 65001`；PowerShell 下 `run.ps1` 会设置 UTF-8。仍然乱码的话，改用 Windows Terminal，
或在运行前执行 `chcp 65001` 并把字体换成等宽中文字体（如 Cascadia Mono + 中文回退）。

**Q：输出的时间和我本地对不上？**
A：`Main` 顶部会打印 JVM 的默认时区和 Locale。第 1、2、3 章刻意用了默认时区来演示"同一个对象在不同时区显示不同"，
其余章节都显式指定了时区，因此结果与你的机器无关。

**Q：为什么有的章节输出特别长？**
A：第 3 章（并发）、第 7 章（DST）、第 10 章（调节器全家桶）内容密度高。可以只跑单章，或者用
`java -cp target/classes com.learn.datetime.Main 7 | more`。

**Q：想加一章怎么办？**
A：在 `src/main/java/com/learn/datetime/` 下新建包和类，写一个 `public static void run()`，
然后在 `Main.CHAPTERS` 里加一行 `new Entry(15, "标题", Ch15Xxx::run)` 即可。

**Q：`target/` 要提交吗？**
A：不要，已在 `.gitignore` 里。

---

## 10. 延伸阅读

- [`java.time` 包官方教程（Oracle）](https://docs.oracle.com/javase/tutorial/datetime/)
- [`java.time` JSR-310 API 文档](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/package-summary.html)
- IANA 时区数据库（tzdata）：JDK 每次升级都会更新，所以**时区规则是会变的**
- ISO-8601 标准：`2024-03-31T12:00:00+08:00[Asia/Shanghai]` 这种写法的出处
