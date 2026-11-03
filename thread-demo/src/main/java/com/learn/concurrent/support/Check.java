package com.learn.concurrent.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 极简断言器，用来把“课堂结论”变成可验证的事实。
 *
 * <p>不引入 JUnit，是为了让整个工程零第三方依赖、离线也能跑。
 * 用法：
 * <pre>
 *   Check.eq("2024 是闰年", true, Year.isLeap(2024));
 *   Check.thrown("2 月 30 日会抛异常", DateTimeException.class,
 *                () -&gt; LocalDate.of(2023, 2, 29));
 * </pre>
 * 全部通过时报告 "ALL PASS"。
 */
public final class Check {

    private static int passed;
    private static int failed;
    private static final List<String> FAILURES = new ArrayList<>();

    private Check() {
    }

    /** 断言两个值相等 */
    public static void eq(String what, Object expected, Object actual) {
        if (Objects.equals(expected, actual)) {
            ok(what, actual);
        } else {
            bad(what, "期望 [" + expected + "] 实际 [" + actual + "]");
        }
    }

    /** 断言条件为真 */
    public static void isTrue(String what, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("     [OK] " + what + "  ->  确实为 true");
        } else {
            bad(what, "期望 true，实际 false");
        }
    }

    /** 断言条件为假 */
    public static void isFalse(String what, boolean condition) {
        if (!condition) {
            passed++;
            System.out.println("     [OK] " + what + "  ->  确实为 false");
        } else {
            bad(what, "期望 false，实际 true");
        }
    }

    /**
     * 断言某段代码会抛出指定异常，并打印异常信息。
     * 如果没抛异常，或者抛的类型不对，都算失败。
     *
     * <p>用自定义的 {@link Action} 而不是 Runnable，是为了让被测代码可以抛受检异常，
     * 例如 {@code ParseException}。
     */
    public static void thrown(String what, Class<? extends Throwable> expected, Action action) {
        try {
            action.run();
            bad(what, "没有抛出异常（期望 " + expected.getSimpleName() + "）");
        } catch (Throwable t) {
            if (expected.isInstance(t)) {
                ok(what, t.getClass().getSimpleName() + ": " + t.getMessage());
            } else {
                bad(what, "抛出了 " + t.getClass().getName() + "，但期望 " + expected.getSimpleName());
            }
        }
    }

    /** 可以抛任意异常的无参动作，便于 Check.thrown 断言受检异常 */
    @FunctionalInterface
    public interface Action {
        void run() throws Exception;
    }

    /** 断言两个 double 在容差内相等 */
    public static void near(String what, double expected, double actual, double tolerance) {
        if (Math.abs(expected - actual) <= tolerance) {
            ok(what, actual);
        } else {
            bad(what, "期望 [" + expected + "] 实际 [" + actual + "] 容差 " + tolerance);
        }
    }

    private static void ok(String what, Object actual) {
        passed++;
        System.out.println("     [OK] " + what + "  ->  " + actual);
    }

    private static void bad(String what, String detail) {
        failed++;
        FAILURES.add(what + " : " + detail);
        System.out.println("     [FAIL] " + what + "  ->  " + detail);
    }

    public static int passedCount() {
        return passed;
    }

    public static int failedCount() {
        return failed;
    }

    /** 打印汇总；全部通过返回 true */
    public static boolean report() {
        Console.blank();
        Console.rule();
        if (passed == 0 && failed == 0) {
            System.out.println("  断言汇总: 本次没有执行任何断言");
        } else if (failed == 0) {
            System.out.println("  断言汇总: " + passed + " 项全部通过 (ALL PASS)");
        } else {
            System.out.println("  断言汇总: " + passed + " 项通过, " + failed + " 项失败");
            for (String f : FAILURES) {
                System.out.println("    - " + f);
            }
        }
        Console.rule();
        return failed == 0;
    }

    /** 给 Main 用：本轮运行结束时清空计数（重复运行同一章时不会累加） */
    public static void reset() {
        passed = 0;
        failed = 0;
        FAILURES.clear();
    }
}
