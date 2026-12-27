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
 *
 * <p>反馈文案全部走语言文件（键前缀 {@code command.block_id.}），
 * 占位符用 {@code %s}，由 {@link PropI18n#text(String, Object...)} 填充。</p>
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
        return PropI18n.text("command.block_id.usage", MIN_INTERVAL, MAX_INTERVAL);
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
            return PropI18n.text("command.block_id.cleared");
        }
        if (head.equals("time")) {
            if (parts.length < 2) return PropI18n.text("command.block_id.time_usage", MIN_INTERVAL, MAX_INTERVAL);
            try {
                int sec = Integer.parseInt(parts[1]);
                if (sec < MIN_INTERVAL || sec > MAX_INTERVAL) {
                    return PropI18n.text("command.block_id.time_range", MIN_INTERVAL, MAX_INTERVAL);
                }
                interval = sec;
                return PropI18n.text("command.block_id.time_set", sec);
            } catch (NumberFormatException e) {
                return PropI18n.text("command.block_id.time_invalid");
            }
        }
        if (head.equals("remove")) {
            if (parts.length < 2) return PropI18n.text("command.block_id.remove_usage");
            int idx = parseIndex(parts[1]);
            if (idx < 0 || idx >= entries.size()) return PropI18n.text("command.block_id.remove_missing", parts[1]);
            String removed = entries.remove(idx);
            return PropI18n.text("command.block_id.removed", idx + 1, removed);
        }
        if (head.equals("add")) {
            if (parts.length < 2) return PropI18n.text("command.block_id.add_usage");
            return append(text.substring(3).trim());
        }
        // set <序号> <指令>：与缩写 //command <序号> <指令> 等价
        if (head.equals("set")) {
            if (parts.length < 3) return PropI18n.text("command.block_id.set_usage");
            return set(parts[1], text.substring(head.length() + 1 + parts[1].length()).trim());
        }

        // 纯数字开头 = set 的缩写
        if (head.matches("\\d{1,2}")) {
            if (parts.length < 2) return PropI18n.text("command.block_id.set_short_usage");
            return set(head, text.substring(head.length()).trim());
        }

        return PropI18n.text("command.block_id.unknown", head);
    }

    /** 按序号覆盖设置一条指令（序号从 1 起）。 */
    private static String set(String indexText, String rawCmd) {
        int idx = parseIndex(indexText);
        if (idx < 0) return PropI18n.text("command.block_id.bad_index");
        if (idx >= MAX_ENTRIES) return PropI18n.text("command.block_id.index_max", MAX_ENTRIES);
        String cmd = normalize(rawCmd);
        if (cmd.isEmpty()) return PropI18n.text("command.block_id.empty_command");
        while (entries.size() <= idx) entries.add("");
        entries.set(idx, cmd);
        return PropI18n.text("command.block_id.set_done", idx + 1, cmd);
    }

    private static String append(String rawCmd) {
        String cmd = normalize(rawCmd);
        if (cmd.isEmpty()) return PropI18n.text("command.block_id.empty_command");
        if (entries.size() >= MAX_ENTRIES) return PropI18n.text("command.block_id.full", MAX_ENTRIES);
        entries.add(cmd);
        return PropI18n.text("command.block_id.added", entries.size(), cmd);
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
        if (entries.isEmpty()) return PropI18n.text("command.block_id.list_empty");
        StringBuilder sb = new StringBuilder(PropI18n.text("command.block_id.list_header", interval));
        for (int i = 0; i < entries.size(); i++) {
            String cmd = entries.get(i);
            sb.append('\n').append(i + 1).append(". ")
                    .append(cmd.isEmpty() ? PropI18n.text("command.block_id.list_blank") : cmd);
        }
        return sb.toString();
    }
}
