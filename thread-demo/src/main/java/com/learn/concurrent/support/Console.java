package com.learn.concurrent.support;

import java.util.List;

/**
 * 控制台输出小工具。
 *
 * <p>设计原则：边框只用 ASCII（= - | +），正文才用中文。
 * 这样无论终端是 UTF-8 还是 GBK，都不会出现半个字符的乱码。
 *
 * <p>另外实现了“东亚宽字符算两列”的宽度计算，保证表格对得齐。
 */
public final class Console {

    /** 键值输出时，左边键名占的显示宽度 */
    private static final int KEY_WIDTH = 26;
    /** 一行分隔线宽度 */
    private static final int LINE_WIDTH = 78;

    private Console() {
    }

    /** 章标题 */
    public static void chapter(int no, String title) {
        blank();
        String bar = "=".repeat(LINE_WIDTH);
        System.out.println(bar);
        System.out.printf("  第 %02d 章  %s%n", no, title);
        System.out.println(bar);
    }

    /** 小节标题，例如 section("1.1 本质：只有一个 long") */
    public static void section(String title) {
        blank();
        System.out.println("  -- " + title + " " + "-".repeat(Math.max(0, LINE_WIDTH - 8 - displayWidth(title))));
    }

    /** 说明文字，可以传多行 */
    public static void note(String... lines) {
        for (String line : lines) {
            System.out.println("     # " + line);
        }
    }

    /** 结论/要点文字 */
    public static void point(String text) {
        System.out.println("     => " + text);
    }

    /** 警示文字 */
    public static void warn(String text) {
        System.out.println("     !! " + text);
    }

    /** 错误/意外情况的文字 */
    public static void err(String text) {
        System.out.println("     ?? " + text);
    }

    /** 对齐的「键 : 值」输出 */
    public static void out(String key, Object value) {
        System.out.println("     " + pad(key, KEY_WIDTH) + " : " + value);
    }

    /** 原样输出一行（前面缩进 5 格） */
    public static void raw(String line) {
        System.out.println("     " + line);
    }

    /** 模拟代码片段，前面加 > 符号 */
    public static void code(String snippet) {
        System.out.println("       > " + snippet);
    }

    /** 空行 */
    public static void blank() {
        System.out.println();
    }

    /** 分隔线 */
    public static void rule() {
        System.out.println("  " + "-".repeat(LINE_WIDTH - 2));
    }

    /** 表格：headers 为表头，rows 为数据行（列数需与表头一致） */
    public static void table(String[] headers, List<String[]> rows) {
        int n = headers.length;
        int[] width = new int[n];
        for (int i = 0; i < n; i++) {
            width[i] = displayWidth(headers[i]);
        }
        for (String[] row : rows) {
            for (int i = 0; i < n; i++) {
                width[i] = Math.max(width[i], displayWidth(cell(row, i)));
            }
        }

        String border = "+" + repeatJoin(n, width, "+") + "+";
        System.out.println("     " + border);
        System.out.print("     |");
        for (int i = 0; i < n; i++) {
            System.out.print(" " + pad(headers[i], width[i]) + " |");
        }
        System.out.println();
        System.out.println("     " + border);
        for (String[] row : rows) {
            System.out.print("     |");
            for (int i = 0; i < n; i++) {
                System.out.print(" " + pad(cell(row, i), width[i]) + " |");
            }
            System.out.println();
        }
        System.out.println("     " + border);
    }

    /** 打印一个 Java 对象的类名（简名），常用于演示多态 */
    public static String typeName(Object o) {
        return o == null ? "null" : o.getClass().getSimpleName();
    }

    private static String cell(String[] row, int i) {
        if (row == null || i >= row.length || row[i] == null) {
            return "";
        }
        return row[i];
    }

    private static String repeatJoin(int n, int[] width, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                sb.append(sep);
            }
            sb.append("-".repeat(width[i] + 2));
        }
        return sb.toString();
    }

    private static String pad(String s, int width) {
        int w = displayWidth(s);
        return w >= width ? s : s + " ".repeat(width - w);
    }

    /**
     * 计算字符串在等宽终端里占的列数。
     * 中日韩文字、全角标点占 2 列，其余占 1 列。
     */
    public static int displayWidth(String s) {
        if (s == null) {
            return 0;
        }
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            w += isWide(cp) ? 2 : 1;
        }
        return w;
    }

    private static boolean isWide(int cp) {
        return (cp >= 0x1100 && cp <= 0x115F)
                || (cp >= 0x2E80 && cp <= 0xA4CF)
                || (cp >= 0xAC00 && cp <= 0xD7A3)
                || (cp >= 0xF900 && cp <= 0xFAFF)
                || (cp >= 0xFE30 && cp <= 0xFE6F)
                || (cp >= 0xFF00 && cp <= 0xFF60)
                || (cp >= 0xFFE0 && cp <= 0xFFE6)
                || (cp >= 0x1F300 && cp <= 0x1FAFF);
    }
}
