# Java 并发编程完全指南（可运行 Demo）

> 16 章 · 150 条断言 · JDK 21 · 零第三方依赖 · 离线可跑

这不是“API 文档翻译”，也不是“抄一遍概念”。每一章都是一个能直接运行的程序：
它会**先把 bug 造出来给你看**，再修给你看，最后用断言把结论钉死。

```
     实测值                     : 80831
     丢失                       : 319169 次        ← 8 个线程各加 5 万次，丢了 30 万
     [OK] 确实出现了丢失更新     ->  确实为 true
```

---

## 1. 30 秒跑起来

需要 **JDK 21+**（虚拟线程那一章用到 21 的 API），不需要 Maven、不需要联网。

```powershell
cd thread-demo

.\run.ps1            # 16 章全跑，约 11 秒
.\run.ps1 7          # 只跑第 7 章（死锁，最直观）
.\run.ps1 list       # 列出章节
.\run.ps1 -Clean     # 清掉 target 重新编译
```

`cmd` 用户用 `run.cmd 7`（参数相同）。

> PowerShell 提示“禁止运行脚本”时：用 `powershell -ExecutionPolicy Bypass -File .\run.ps1 7`，
> 或者直接用 `.\run.cmd 7`。

也可以走 Maven（IDE 导入 / 打 jar）：

```bash
mvn -o compile
mvn -o package
java -jar target/thread-demo.jar 7
```

---

## 2. 并发为什么难：先记住这张图

```
        你写的代码                    CPU 实际做的
   ┌──────────────────┐        ┌───────────────────────────┐
   │  value++         │        │ 读 value → 寄存器          │
   │                  │  ==>   │ +1                         │
   │                  │        │ 写回 value                 │
   └──────────────────┘        └───────────────────────────┘
             ↑                            ↑
       看起来是一步                  实际是三歩，中间可能被切走

   三个维度，缺一不可：
   ┌──────────┬────────────────────────────┬──────────────────────┐
   │ 原子性   │ 操作会不会被打断            │ 锁 / 原子类           │
   │ 可见性   │ 一个线程的写，别人何时能看见 │ volatile / 锁 / final │
   │ 有序性   │ 代码顺序会不会被重排        │ volatile / 锁 / final │
   └──────────┴────────────────────────────┴──────────────────────┘
```

一句话：**并发 bug 不是“代码写错了”，而是“你以为的顺序 / 你以为的可见性”不存在。**

---

## 3. 章节目录

| # | 章节 | 你会亲眼看到 |
|---|---|---|
| 1 | 线程基础 | 六种状态、`start()` vs `run()`、`interrupt` 让 sleep 抛异常 |
| 2 | 竞态条件 | 8 线程各加 5 万次，**丢掉 30 万次**；`volatile` 也救不了 |
| 3 | synchronized | 锁了两个不同对象 = 没锁；实例锁与类锁互不阻塞 |
| 4 | JMM | `happens-before`、volatile 发布、DCL 为什么必须 volatile |
| 5 | 不可变 & ThreadLocal | 线程池复用导致**上下文串号**（任务 2 看到任务 1 的数据） |
| 6 | Lock 体系 | `tryLock` 超时、`Condition` 双队列、读写锁并行 |
| 7 | 死锁 | **100% 复现死锁**，用 `ThreadMXBean` 检测出来，再修好 |
| 8 | 原子类 & CAS | ABA 骗过 CAS，带版本号就骗不过 |
| 9 | 并发容器 | HashMap 并发写丢数据；`computeIfAbsent` 只算一次 |
| 10 | 同步器 | 发令枪、栅栏、信号量限流（实测最大并发正好 3） |
| 11 | 线程池 | 8 个任务 → 接受 6 拒绝 2；四种拒绝策略逐一对比 |
| 12 | Future / CompletableFuture | 3 个 300ms 任务并行只要 ~300ms；超时与兜底 |
| 13 | 虚拟线程 | **一万个线程只花 ~900ms**（平台线程早 OOM 了） |
| 14 | ForkJoin / 并行流 | 并行流里改共享变量 → 结果算错 |
| 15 | 性能与诊断 | 带预热的三种计数器对比；BLOCKED 线程数观测 |
| 16 | 设计模式与清单 | 20 个坑 + 决策树 + 上线自查 |

每章都能单独跑：`.\run.ps1 <章号>`。

---

## 4. 三条学习路线

### 路线 A：先建立“痛感”（1 小时）

```
第 2 章（丢失更新） → 第 7 章（死锁） → 第 11 章（线程池拒绝）
```

先看到 bug 长什么样，比先背 happens-before 有效得多。

### 路线 B：系统学（3 天）

| 天 | 章节 | 主题 |
|---|---|---|
| 第 1 天 | 1 → 2 → 3 → 4 → 5 | 原子性、可见性、不可变 |
| 第 2 天 | 6 → 7 → 8 → 9 → 10 | 锁、死锁、CAS、容器、同步器 |
| 第 3 天 | 11 → 12 → 13 → 14 → 15 → 16 | 工程化：线程池、异步、虚拟线程、诊断 |

### 路线 C：面试前（2 小时）

```
第 4 章（JMM + DCL）→ 第 7 章（死锁四条件）→ 第 8 章（CAS/ABA）
→ 第 11 章（线程池七参数）→ 第 13 章（虚拟线程）
```

---

## 5. 十条必须记住的结论

1. **`i++` 不是原子操作**，它是读-改-写三步；`volatile` 只保证可见性，不保证原子性。
2. **锁的是对象，不是代码块**；锁了不同对象等于没锁，锁字段必须是 `private final`。
3. **`synchronized` 可重入**（靠持有计数），所以同步方法之间可以互相调用。
4. **死锁四条件**：互斥、持有并等待、不可剥夺、循环等待；破坏任意一个即可。
5. **DCL 的 `instance` 必须 `volatile`**，否则别的线程可能看到“构造了一半”的对象。
6. **`ThreadLocal` 在线程池里必须 `remove()`**，否则上下文污染 + 内存泄漏。
7. **线程池先排队、后扩容**：只有队列满了才创建超过 core 的线程。
8. **无界队列是内存炸弹**，所以阿里规约禁止 `Executors` 的工厂方法。
9. **虚拟线程解决的是“并发密度”，不是“算得更快”**；CPU 密集用它没有收益。
10. **并发 bug 不一定复现**，“我测了没问题”永远不是证据。

---

## 6. 线程安全决策树（贴在手边）

```
这段状态会被多个线程访问吗？
├─ 不会 ────────────────► 不用管（局部变量、单线程对象）
└─ 会
   ├─ 能做成不可变吗？ ───► final 字段 + 无 setter，别加锁
   ├─ 能线程私有吗？ ─────► ThreadLocal / 每线程一份
   ├─ 有现成并发容器吗？ ─► ConcurrentHashMap / BlockingQueue / AtomicXxx
   ├─ 多个变量要一致吗？ ─► synchronized / ReentrantLock
   ├─ 要超时/可中断/多条件？ ► ReentrantLock + Condition
   └─ 读远多于写？ ───────► ReadWriteLock / CopyOnWrite / StampedLock
```

顺序很重要：**先想“不共享”，再想“用现成的”，最后才自己加锁。**

---

## 7. 可以直接抄进团队规范的约定

```java
// ✅ 线程必须有名
ThreadFactory factory = r -> new Thread(r, "order-worker-" + seq.incrementAndGet());

// ✅ 锁对象是 private final，锁里不做 IO、不调外部回调
private final Object lock = new Object();

// ✅ 线程池手动创建：有界队列 + 明确拒绝策略 + 命名 + 关闭
new ThreadPoolExecutor(8, 16, 60, SECONDS,
        new ArrayBlockingQueue<>(1000), factory, new CallerRunsPolicy());

// ✅ ThreadLocal 必须在 finally 里 remove
try { CONTEXT.set(user); ... } finally { CONTEXT.remove(); }

// ✅ "现在"用 Clock 注入，不用 LocalDate.now()（可测试）
// ✅ 并行流只用于无状态 CPU 计算；IO 用虚拟线程或自定义池
// ❌ 禁止：Executors.newFixedThreadPool、共享 SimpleDateFormat、
//          锁 String/包装类、无超时的 get()/lock()、Thread.stop()
```

---

## 8. 目录结构

```
thread-demo/
├── README.md                 ← 你正在看的这份
├── run.ps1 / run.cmd         ← 一键编译 + 运行
├── pom.xml                   ← 可选，供 IDE 导入 / 打包
├── docs/
│   ├── 01-并发心智模型.md      ← 原子性/可见性/有序性 + happens-before
│   ├── 02-锁与同步选型.md      ← 什么时候用哪种锁（含对照表）
│   ├── 03-线程池与异步实践.md   ← 参数、拒绝策略、容量、CompletableFuture
│   ├── 04-速查表.md           ← 一页纸 cheat sheet
│   └── 05-练习题.md           ← 20 道练习 + 参考答案
└── src/main/java/com/learn/concurrent/
    ├── Main.java              ← 章节调度器
    ├── support/               ← Console / Check / Threads / Diagnostics
    └── ch01_basics … ch16_patterns
```

---

## 9. 这个 Demo 为什么可信

并发 Demo 最容易变成“看起来能跑，其实什么都没证明”。本项目的处理方式：

- **同时起跑**：`Threads.startTogether()` 用两个 `CountDownLatch` 让所有线程真正同时开始，
  否则线程是串行起来的，根本撞不上。
- **重试直到复现**：竞态类 Demo 最多重试 5 轮；5 轮都没复现就如实打印“未复现”，
  并解释“这就是可见性 bug 的可怕之处”。
- **能确定就确定**：死锁用 latch 强制两个线程各持一把锁；ABA 用 latch 卡住中间步骤；
  线程池溢出用固定参数 + 阻塞任务。这些 100% 可复现。
- **留足余量**：所有耗时断言都用宽松阈值（比如 300ms 的任务断言 `< 700ms`），
  避免机器慢一点就红。
- **收尾干净**：线程池一律 `shutdown`，死锁线程设成 daemon（它们会永远卡住，这是刻意的证据）。

150 条断言全部通过时，最后一行是 `ALL PASS`；任何一条失败都会列出原因并以退出码 1 结束。

---

## 10. 常见问题

**Q：跑完第 7 章后，JVM 里是不是永远留着两个死锁线程？**
A：是，这是故意的——它们就是死锁的现场证据。它们是 daemon，不会阻止 JVM 退出。
第 15 章的线程转储里还能看到它们（名字以 `ch07-deadlock` 开头）。

**Q：为什么有的结果每次都不一样？**
A：并发本来就受调度、核数、JIT 影响。数值会变，但**结论**（丢了多少、有没有死锁、
拒绝几个）是稳定的。断言只验证结论，不验证具体数字。

**Q：第 4 章的可见性实验一定要复现吗？**
A：不需要，也不保证。x86 + 现代 JIT 经常不出现。Demo 会如实告诉你“本次未复现”，
并解释为什么这不代表代码没问题。

**Q：可以只跑一章吗？**
A：可以，`.\run.ps1 7`。各章之间唯一的耦合是第 7 章留下的死锁线程（daemon），不影响其他章。

**Q：为什么要求 JDK 21？**
A：第 13 章用 `Thread.ofVirtual()`、`Executors.newVirtualThreadPerTaskExecutor()`，
这些是 21 才正式发布的。其余章节在 17 上也能跑。

---

## 11. 延伸阅读

- 《Java 并发编程实战》（Brian Goetz）—— 理论部分的最佳参考
- 《Java 并发编程的艺术》—— 中文，JMM 与锁的实现讲得细
- [JEP 444: Virtual Threads](https://openjdk.org/jeps/444)
- [JEP 491: Synchronize Virtual Threads without Pinning](https://openjdk.org/jeps/491)（JDK 24）
- [JMH](https://openjdk.org/projects/code-tools/jmh/) —— 想认真测性能就用它
