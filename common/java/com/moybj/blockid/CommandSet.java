package com.moybj.blockid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 指令集：一串按顺序执行的 WorldEdit 指令，外加执行间隔。
 *
 * <p>这里只做数据与文本解析（loader 无关）；真正执行由各版本的 {@code ChatCommands} 负责，
 * 因为 1.20.1 有发送指令的接口、1.19.2 只能复制。</p>
 *
 * <p>玩家用法（聊天栏，指令名全小写，对齐社区/Brigadier 命名惯例；参数标记沿用
 * WorldEdit 帮助的 {@code <必填>} 写法）：</p>
 * <pre>
 * //command set 1 set grass_block   设置第 1 条（覆盖）
 * //command add replace dirt stone  追加一条
 * //command remove 1                删除第 1 条
 * //command list                    查看全部（含间隔）
 * //command clear                   清空
 * //command time 2                  执行间隔 2 秒（1–60）
 * //command start                   开始（需再发 confirm 确认）
 * //command confirm                 确认执行
 * //command stop                    中止
 * //command 1 set grass_block       缩写：等价于 set
 * </pre>
 */
public final class CommandSet {

    /** 最多存多少条，避免误操作时一次连发过多。 */
    public static final int MAX_ENTRIES = 16;
    public static final int MIN_INTERVAL = 1;
    public static final int MAX_INTERVAL = 60;

    private static final List<String> entries = new ArrayList<>();
    private static int interval = 2;

    private CommandSet() {
    }

    public static List<String> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public static int size() {
        return entries.size();
    }

    public static int getInterval() {
        return interval;
    }

    public static String get(int index) {
        return index >= 0 && index < entries.size() ? entries.get(index) : null;
    }

    public static void clear() {
        entries.clear();
    }

    /** 把玩家写的指令规整成「不带 // 前缀」的形式，执行时再补。 */
    public static String normalize(String raw) {
        String s = raw == null ? "" : raw.trim();
        while (s.startsWith("/")) s = s.substring(1).trim();
        return s;
    }

    /**
     * WorldEdit 风格的用法帮助：子指令 {@code <必填>} 参数，
     * 裸发 {@code //command} 时回给玩家。
     */
    public static String usage() {
        return "用法："
                + "\n//command set <序号> <指令>  设置第 N 条（覆盖）"
                + "\n//command add <指令>         追加一条"
                + "\n//command remove <序号>      删除第 N 条"
                + "\n//command list               查看全部（含间隔）"
                + "\n//command clear              清空"
                + "\n//command time <秒>          执行间隔（" + MIN_INTERVAL + "–" + MAX_INTERVAL + "）"
                + "\n//command start              开始执行（选区过大需确认）"
                + "\n//command stop               中止"
                + "\n缩写：//command <序号> <指令> 等价于 set";
    }

    /**
     * 处理一条 {@code //command} 之后的参数（控制词 start/confirm/stop 由调用方处理）。
     *
     * @param args 已去掉 「//command」 前缀的其余文本，例如 {@code "1 set grass_block"}
     * @return 给玩家看的结果文本（可能多行）
     */
    public static String handle(String args) {
        String text = args == null ? "" : args.trim();
        if (text.isEmpty()) return usage();
        if (text.equalsIgnoreCase("list")) return list();

        String[] parts = text.split("\\s+");
        String head = parts[0].toLowerCase();

        if (head.equals("clear")) {
            entries.clear();
            return "指令集已清空";
        }
        if (head.equals("time")) {
            if (parts.length < 2) return "用法：//command time <秒>（" + MIN_INTERVAL + "–" + MAX_INTERVAL + "）";
            try {
                int sec = Integer.parseInt(parts[1]);
                if (sec < MIN_INTERVAL || sec > MAX_INTERVAL) {
                    return "间隔需在 " + MIN_INTERVAL + "–" + MAX_INTERVAL + " 秒之间";
                }
                interval = sec;
                return "执行间隔已设为 " + sec + " 秒";
            } catch (NumberFormatException e) {
                return "间隔要写整数秒，例如 //command time 2";
            }
        }
        if (head.equals("remove")) {
            if (parts.length < 2) return "用法：//command remove <序号>";
            int idx = parseIndex(parts[1]);
            if (idx < 0 || idx >= entries.size()) return "没有第 " + parts[1] + " 条";
            String removed = entries.remove(idx);
            return "已删除第 " + (idx + 1) + " 条：" + removed;
        }
        if (head.equals("add")) {
            if (parts.length < 2) return "用法：//command add <指令>，例如 //command add set stone";
            return append(text.substring(3).trim());
        }
        // set <序号> <指令>：与缩写 //command <序号> <指令> 等价
        if (head.equals("set")) {
            if (parts.length < 3) return "用法：//command set <序号> <指令>";
            return set(parts[1], text.substring(head.length() + 1 + parts[1].length()).trim());
        }

        // 纯数字开头 = set 的缩写
        if (head.matches("\\d{1,2}")) {
            if (parts.length < 2) return "用法：//command <序号> <指令>";
            return set(head, text.substring(head.length()).trim());
        }

        return "未知子指令：" + head + "\n输入 //command 查看用法";
    }

    /** 按序号覆盖设置一条指令（序号从 1 起）。 */
    private static String set(String indexText, String rawCmd) {
        int idx = parseIndex(indexText);
        if (idx < 0) return "序号要写正整数，例如 //command set 1 set stone";
        if (idx >= MAX_ENTRIES) return "序号最大 " + MAX_ENTRIES;
        String cmd = normalize(rawCmd);
        if (cmd.isEmpty()) return "指令不能为空";
        while (entries.size() <= idx) entries.add("");
        entries.set(idx, cmd);
        return "第 " + (idx + 1) + " 条已设为：" + cmd;
    }

    private static String append(String rawCmd) {
        String cmd = normalize(rawCmd);
        if (cmd.isEmpty()) return "指令不能为空";
        if (entries.size() >= MAX_ENTRIES) return "最多 " + MAX_ENTRIES + " 条，先 remove 或 clear";
        entries.add(cmd);
        return "已追加第 " + entries.size() + " 条：" + cmd;
    }

    private static int parseIndex(String s) {
        try {
            int n = Integer.parseInt(s);
            return n - 1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String list() {
        if (entries.isEmpty()) return "指令集为空。用 //command set 1 set stone 或 //command add set stone 添加";
        StringBuilder sb = new StringBuilder("指令集（间隔 " + interval + " 秒）：");
        for (int i = 0; i < entries.size(); i++) {
            String cmd = entries.get(i);
            sb.append('\n').append(i + 1).append(". ").append(cmd.isEmpty() ? "（空）" : cmd);
        }
        return sb.toString();
    }
}
