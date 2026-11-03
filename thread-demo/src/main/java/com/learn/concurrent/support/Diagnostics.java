package com.learn.concurrent.support;

import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于 {@link ThreadMXBean} 的运行时诊断：死锁检测、线程快照。
 *
 * <p>这些能力正是 jstack / jcmd 的底层来源，所以 Demo 里可以直接验证。
 */
public final class Diagnostics {

    private Diagnostics() {
    }

    public static ThreadMXBean mx() {
        return ManagementFactory.getThreadMXBean();
    }

    /** 返回死锁线程的 id；没有死锁返回 null */
    public static long[] findDeadlockedThreads() {
        return mx().findDeadlockedThreads();
    }

    /** 把死锁线程的信息整理成可读文本 */
    public static List<String> deadlockReport() {
        List<String> lines = new ArrayList<>();
        long[] ids = findDeadlockedThreads();
        if (ids == null) {
            lines.add("未检测到死锁");
            return lines;
        }
        ThreadInfo[] infos = mx().getThreadInfo(ids, true, false);
        for (ThreadInfo info : infos) {
            if (info == null) {
                continue;
            }
            LockInfo lock = info.getLockInfo();
            lines.add(info.getThreadName()
                    + " 持有 " + describeLocks(info.getLockedMonitors())
                    + " 等待 " + (lock == null ? "-" : lock.getClassName())
                    + " (被 " + info.getLockOwnerName() + " 持有)");
        }
        return lines;
    }

    private static String describeLocks(java.lang.management.MonitorInfo[] monitors) {
        if (monitors == null || monitors.length == 0) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        for (var m : monitors) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(m.getClassName());
        }
        return sb.toString();
    }

    /** 当前 JVM 中状态为 BLOCKED / WAITING / TIMED_WAITING 的线程数（粗略的“并发压力”指标） */
    public static int contentiousThreadCount() {
        int n = 0;
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            switch (t.getState()) {
                case BLOCKED, WAITING, TIMED_WAITING -> n++;
                default -> {
                }
            }
        }
        return n;
    }

    /** 打印某线程的栈（最多 frames 行） */
    public static void printStack(Thread t, int frames) {
        StackTraceElement[] stack = t.getStackTrace();
        Console.out(t.getName(), "栈深度 " + stack.length + "，前 " + Math.min(frames, stack.length) + " 帧：");
        for (int i = 0; i < Math.min(frames, stack.length); i++) {
            Console.raw("    at " + stack[i]);
        }
    }
}
