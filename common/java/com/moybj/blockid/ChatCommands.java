package com.moybj.blockid;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 指令集的执行器：接 {@code //command ...}（注册成客户端指令），按间隔逐条执行。
 *
 * <p>安全设计：{@code start} 先读选区体积，超过阈值才要求确认；确认用聊天里的
 * 可点击按钮，不必手打 confirm；期间可随时 {@code stop}。</p>
 *
 * <p>1.20.1 能通过 {@link WorldEditIntegration#runFullCommand} 真正发送指令；
 * 若某个版本没有发送接口，把 {@code executable} 置 false，退化为逐条复制。</p>
 */
public final class ChatCommands {

    /** 选区体积超过它就要额外确认。 */
    public static final long CONFIRM_THRESHOLD = 150_000L;

    /** 英文/旧版 WE：20x10x5 或 20×10×5 */
    private static final Pattern SIZE_PATTERN =
            Pattern.compile("(\\d{1,6})\\s*[x\\u00d7]\\s*(\\d{1,6})\\s*[x\\u00d7]\\s*(\\d{1,6})");
    /** 中文 WE：「大小: (17, 2, 17)」这种逗号三元组 */
    private static final Pattern TRIPLE_PATTERN =
            Pattern.compile("\\((\\d{1,6})\\s*,\\s*(\\d{1,6})\\s*,\\s*(\\d{1,6})\\)");
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b(\\d{1,9})\\b");

    private static boolean pendingConfirm = false;
    private static boolean measuring = false;
    private static boolean running = false;
    private static boolean executable = true;
    private static int index = 0;
    private static int cooldown = 0;
    private static long confirmDeadline = 0;
    private static long measureDeadline = 0;

    private ChatCommands() {
    }

    // ================= 入口 =================

    /** 由客户端指令 {@code //command} 调用。 */
    public static void handleArgs(String args) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String text = args == null ? "" : args.trim();
        String head = text.isEmpty() ? "" : text.split("\\s+")[0].toLowerCase();

        if (head.equals("start")) { requestStart(mc); return; }
        if (head.equals("confirm")) { confirm(mc); return; }
        if (head.equals("stop")) { stop(mc, PropI18n.text("command.block_id.stopped")); return; }
        tip(mc, CommandSet.handle(text));
    }

    // ================= 状态机 =================

    private static void requestStart(Minecraft mc) {
        if (CommandSet.size() == 0) {
            tip(mc, PropI18n.text("command.block_id.start_empty"));
            return;
        }
        if (running) {
            tip(mc, PropI18n.text("command.block_id.start_running"));
            return;
        }
        if (WorldEditIntegration.isWorldEditLoaded()) {
            measuring = true;
            measureDeadline = System.currentTimeMillis() + 1500L;
            WorldEditIntegration.runFullCommand("//size");
            tip(mc, PropI18n.text("command.block_id.measuring"));
            return;
        }
        requireConfirm(mc, null);
    }

    /** 由聊天/系统消息钩子调用：测量阶段收到含尺寸的回复就算体积。 */
    public static void onReceiveMessage(String text) {
        if (!measuring || text == null) return;
        Long volume = parseVolume(text);
        if (volume == null) return;
        measuring = false;
        Minecraft mc = Minecraft.getInstance();
        if (volume > CONFIRM_THRESHOLD) {
            requireConfirm(mc, volume);
        } else {
            tip(mc, PropI18n.text("command.block_id.measured_small", volume));
            begin(mc);
        }
    }

    /**
     * 从 //size 回包取体积。两种格式都认：AxBxC 与括号逗号三元组；
     * 用「三元组乘积 == 消息里单独出现的数字」确认，避免把坐标当尺寸。
     */
    public static Long parseVolume(String text) {
        Matcher m = SIZE_PATTERN.matcher(text);
        if (m.find()) {
            return Long.parseLong(m.group(1)) * Long.parseLong(m.group(2)) * Long.parseLong(m.group(3));
        }
        List<Long> products = new ArrayList<>();
        Matcher t = TRIPLE_PATTERN.matcher(text);
        while (t.find()) {
            products.add(Long.parseLong(t.group(1)) * Long.parseLong(t.group(2)) * Long.parseLong(t.group(3)));
        }
        if (products.isEmpty()) return null;
        Set<Long> numbers = new HashSet<>();
        Matcher nm = NUMBER_PATTERN.matcher(text);
        while (nm.find()) numbers.add(Long.parseLong(nm.group(1)));
        for (Long p : products) {
            if (numbers.contains(p)) return p;
        }
        long max = 0;
        for (Long p : products) max = Math.max(max, p);
        return max > 0 ? max : null;
    }

    private static void requireConfirm(Minecraft mc, Long volume) {
        pendingConfirm = true;
        confirmDeadline = System.currentTimeMillis() + 10_000L;
        String head = volume == null
                ? PropI18n.text("command.block_id.confirm_no_volume")
                : PropI18n.text("command.block_id.confirm_volume", volume, CONFIRM_THRESHOLD);
        tip(mc, head + "\n" + PropI18n.text("command.block_id.confirm_prompt",
                CommandSet.getInterval(), CommandSet.size()));
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    clickable(PropI18n.text("command.block_id.btn_confirm"), "//command confirm",
                            net.minecraft.ChatFormatting.GREEN, PropI18n.text("command.block_id.btn_confirm_hover"))
                            .append(Component.literal("  "))
                            .append(clickable(PropI18n.text("command.block_id.btn_cancel"), "//command stop",
                                    net.minecraft.ChatFormatting.RED, PropI18n.text("command.block_id.btn_cancel_hover"))),
                    false);
        }
    }

    private static void begin(Minecraft mc) {
        pendingConfirm = false;
        running = true;
        index = 0;
        cooldown = CommandSet.getInterval() * 20;
        tip(mc, PropI18n.text("command.block_id.started", CommandSet.size()));
    }

    private static void confirm(Minecraft mc) {
        if (!pendingConfirm) {
            tip(mc, PropI18n.text("command.block_id.confirm_none"));
            return;
        }
        if (System.currentTimeMillis() > confirmDeadline) {
            pendingConfirm = false;
            tip(mc, PropI18n.text("command.block_id.confirm_timeout"));
            return;
        }
        begin(mc);
    }

    public static void stop(Minecraft mc, String reason) {
        boolean was = running || pendingConfirm || measuring;
        running = false;
        pendingConfirm = false;
        measuring = false;
        index = 0;
        cooldown = 0;
        if (was && mc.player != null) tip(mc, reason);
    }

    /** 每个客户端 tick 调一次。 */
    public static void tick(Minecraft mc) {
        if (measuring && System.currentTimeMillis() > measureDeadline) {
            measuring = false;
            if (mc.player != null) requireConfirm(mc, null);
        }
        if (pendingConfirm && System.currentTimeMillis() > confirmDeadline) {
            pendingConfirm = false;
            if (mc.player != null) tip(mc, PropI18n.text("command.block_id.confirm_timeout_cancelled"));
        }
        if (!running) return;
        if (mc.player == null) {
            stop(mc, PropI18n.text("command.block_id.player_gone"));
            return;
        }
        if (cooldown > 0) { cooldown--; return; }

        String cmd = CommandSet.get(index);
        if (cmd == null || cmd.isEmpty()) {
            index++;
            if (index >= CommandSet.size()) {
                stop(mc, PropI18n.text("command.block_id.finished"));
            } else {
                cooldown = 1;
            }
            return;
        }
        execute(mc, cmd);
        index++;
        if (index >= CommandSet.size()) {
            stop(mc, PropI18n.text("command.block_id.finished"));
        } else {
            cooldown = CommandSet.getInterval() * 20;
        }
    }

    private static void execute(Minecraft mc, String cmd) {
        String full = "//" + CommandSet.normalize(cmd);
        if (executable) {
            WorldEditIntegration.runFullCommand(full);
        } else {
            mc.keyboardHandler.setClipboard(full);
            tip(mc, PropI18n.text("command.block_id.copied_fallback", full));
        }
    }

    /** 给界面用的状态文本，例如「指令集 3 条 · 2s · 运行中 1/3」。 */
    public static String statusText() {
        String state = running ? PropI18n.text("command.block_id.state_running", index, CommandSet.size())
                : measuring ? PropI18n.text("command.block_id.state_measuring")
                : pendingConfirm ? PropI18n.text("command.block_id.state_pending")
                : PropI18n.text("command.block_id.state_ready");
        return PropI18n.text("command.block_id.status", CommandSet.size(), CommandSet.getInterval(), state);
    }

    // ================= 补全（按 WE 指令的参数表分位置派发） =================

    /** WE 指令的参数类型。NUMBER 不补全（由玩家自己输入）。 */
    private enum ArgKind { PATTERN, MASK, NUMBER, OFFSET, OTHER }

    /** 指令 -> 参数类型表；表里没有的指令不做补全猜测。 */
    private static final java.util.Map<String, ArgKind[]> WE_SPEC = new java.util.HashMap<>();

    private static void spec(String command, ArgKind... kinds) {
        WE_SPEC.put(command, kinds);
    }

    static {
        // 由 WorldEdit 7.2.12 源码的 @Command / @Arg 注解解析生成（与 05-开发文档/Block_ID-指令补全参数表.xlsx 同源）
        ArgKind P = ArgKind.PATTERN, M = ArgKind.MASK, N = ArgKind.NUMBER,
                O = ArgKind.OFFSET, X = ArgKind.OTHER;
        spec("area", N);
        spec("ascend", N);
        spec("biome", X, N, X);
        spec("biomelist", N);
        spec("butcher", N);
        spec("calculate", X);
        spec("ceil", N);
        spec("center", P);
        spec("chunk", X);
        spec("clipboard", M);
        spec("contract", N, N, X);
        spec("copy", M);
        spec("count", M);
        spec("cs", X, X);
        spec("curve", P, N);
        spec("cut", P, M);
        spec("cyl", P, N, N);
        spec("cylinder", P, N, N);
        spec("deform", X);
        spec("delchunks", X);
        spec("delete", X);
        spec("descend", N);
        spec("distr", N);
        spec("drain", N);
        spec("drawsel", X);
        spec("extinguish", N);
        spec("faces", P);
        spec("fast", X);
        spec("fill", P, N, N);
        spec("fillr", P, N, N);
        spec("fixlava", N);
        spec("fixwater", N);
        spec("flip", X);
        spec("floodfill", P, N);
        spec("flora", N);
        spec("forest", X, N);
        spec("forestgen", N, X, N);
        spec("generate", P, X);
        spec("generatebiome", X, X);
        spec("gmask", M);
        spec("gravity", N, N);
        spec("green", N, N);
        spec("hcyl", P, N, N);
        spec("heightmap", X, N, X);
        spec("help", N, X);
        spec("hollow", N, P);
        spec("hpyramid", P, N);
        spec("hsphere", P, N);
        spec("inset", N);
        spec("limit", N);
        spec("line", P, N);
        spec("list", N);
        spec("listchunks", N);
        spec("load", X, X);
        spec("lower", X, N);
        spec("lrbuild", P, P);
        spec("mask", M);
        spec("material", P);
        spec("move", N, O, P, M);
        spec("none", P, N);
        spec("outset", N);
        spec("overlay", P);
        spec("paste", M);
        spec("perf", X);
        spec("pos1", X);
        spec("pos2", X);
        spec("pumpkins", N);
        spec("pyramid", P, N);
        spec("raise", X, N);
        spec("range", N);
        spec("recursive", N);
        spec("redo", N, X);
        spec("regen", X);
        spec("remove", X, N);
        spec("removeabove", N, N);
        spec("removebelow", N, N);
        spec("removenear", M, N);
        spec("reorder", X);
        spec("repl", P);
        spec("replace", M, P);
        spec("replacenear", N, M, P);
        spec("restore", X);
        spec("rotate", N, N, N);
        spec("save", X, X);
        spec("set", P);
        spec("setbiome", X);
        spec("shift", N, X);
        spec("size", N);
        spec("smooth", N, M);
        spec("snow", X, N);
        spec("sphere", P, N);
        spec("stack", N, O, M);
        spec("stacker", N, M);
        spec("thaw", N, N);
        spec("timeout", N);
        spec("toggleplace", N, X);
        spec("trace", N, X);
        spec("tracemask", M);
        spec("tree", X);
        spec("undo", N, X);
        spec("up", N);
        spec("walls", P);
        spec("watchdog", X);
        spec("world", X);
    }

    /** 补全 WE 指令名（参数表里登记过的）。 */
    public static List<String> suggestWe(String remaining) {
        String tail = remaining == null ? "" : remaining.trim().toLowerCase();
        List<String> out = new ArrayList<>();
        for (String v : WE_SPEC.keySet()) {
            if (v.startsWith(tail)) out.add(v);
        }
        Collections.sort(out);
        return out;
    }

    /**
     * 参数位置的补全入口：按「第几个参数」决定补什么。
     * 已输入的部分会原样拼回建议里——贪婪参数是整段替换，不拼回去会把前面的内容吃掉。
     */
    public static List<String> suggestArgs(String weCommand, String remaining) {
        if (weCommand == null || remaining == null) return Collections.emptyList();
        String[] tokens = remaining.split(" ", -1);
        int pos = tokens.length - 1;
        String current = tokens[pos];
        String prefix = remaining.substring(0, remaining.length() - current.length());

        ArgKind[] kinds = WE_SPEC.get(weCommand.toLowerCase());
        if (kinds == null) {
            // 表里没登记的指令：只要已经开始写参数，就仍按方块补全，别让玩家一无所获
            return pos >= 1 ? suggestPattern(prefix, current) : Collections.emptyList();
        }
        if (pos < 0 || pos >= kinds.length) return Collections.emptyList();

        switch (kinds[pos]) {
            case NUMBER:
                return Collections.emptyList();
            case OTHER:
                return Collections.emptyList();
            case OFFSET:
                return suggestDirection(prefix, current);
            case MASK:
            case PATTERN:
            default:
                // 掩码也按方块补全（WorldEdit 的掩码接受方块与状态）
                return suggestPattern(prefix, current);
        }
    }

    private static List<String> suggestDirection(String prefix, String typed) {
        String t = typed.trim().toLowerCase();
        List<String> out = new ArrayList<>();
        for (String d : new String[]{"north", "south", "east", "west", "up", "down",
                "n", "s", "e", "w", "u", "d"}) {
            if (d.startsWith(t)) out.add(prefix + d);
        }
        return out;
    }

    /** 方块模式补全：方块 ID → 进入方括号 → 属性 → 取值（对齐 WE 的 SuggestionHelper）。 */
    private static List<String> suggestPattern(String prefix, String typed) {
        // 先按「括号外的最后一个逗号」切出当前方块，逗号前面是同一模式里已写好的部分
        int comma = -1, depth = 0;
        for (int i = 0; i < typed.length(); i++) {
            char c = typed.charAt(i);
            if (c == '[') depth++;
            else if (c == ']') depth = Math.max(0, depth - 1);
            else if (c == ',' && depth == 0) comma = i;
        }
        String head = prefix + (comma >= 0 ? typed.substring(0, comma + 1) : "");
        String seg = comma >= 0 ? typed.substring(comma + 1) : typed;

        // 掩码修饰：!表示排除，50% 表示概率；补全时要原样保留
        String mod = "";
        if (seg.startsWith("!")) {
            mod = "!";
            seg = seg.substring(1);
        } else {
            int pct = seg.indexOf('%');
            if (pct > 0 && seg.substring(0, pct).matches("\\d{1,3}")) {
                mod = seg.substring(0, pct + 1);
                seg = seg.substring(pct + 1);
            }
        }
        String base = head + mod;

        int bracket = seg.indexOf('[');
        if (bracket >= 0 && seg.indexOf(']', bracket) < 0) {
            return suggestState(base, seg.substring(0, bracket).trim(), seg.substring(bracket + 1));
        }
        return suggestBlockId(base, seg.trim());
    }

    private static List<String> suggestBlockId(String prefix, String typed) {
        String t = typed.toLowerCase();
        int comma = t.lastIndexOf(',');
        String head = prefix + (comma >= 0 ? typed.substring(0, comma + 1) : "");
        String tail = comma >= 0 ? t.substring(comma + 1) : t;
        List<String> out = new ArrayList<>();
        for (String v : suggestBlockIds()) {
            if (v.toLowerCase().startsWith(tail)) {
                out.add(head + v);
                if (out.size() >= 80) break;
            }
        }
        for (String v : suggestBlockIds()) {
            if (v.equalsIgnoreCase(tail) && hasProperties(v)) {
                out.add(0, head + v + "[");
                break;
            }
        }
        return out;
    }

    private static List<String> suggestState(String prefix, String blockId, String props) {
        List<String> out = new ArrayList<>();
        if (!props.equals(props.toLowerCase())) return out;
        net.minecraft.world.level.block.state.BlockState state = stateOf(blockId);
        if (state == null) return out;

        List<net.minecraft.world.level.block.state.properties.Property<?>> all = new ArrayList<>(state.getProperties());
        Set<String> used = new HashSet<>();
        String[] parts = props.split(",", -1);
        String base = prefix + blockId + "[";

        for (int i = 0; i < parts.length; i++) {
            String[] kv = parts[i].split("=");
            String name = kv[0].toLowerCase();
            boolean isLast = i == parts.length - 1;

            if (!isLast) {
                if (kv.length != 2 || findProperty(all, name) == null) return out;
                used.add(name);
                base += parts[i] + ",";
                continue;
            }

            if (kv.length == 1) {
                List<net.minecraft.world.level.block.state.properties.Property<?>> hit = new ArrayList<>();
                for (net.minecraft.world.level.block.state.properties.Property<?> prop : all) {
                    if (!used.contains(prop.getName()) && prop.getName().startsWith(name)) hit.add(prop);
                }
                if (hit.size() == 1) {
                    net.minecraft.world.level.block.state.properties.Property<?> prop = hit.get(0);
                    for (String v : valueNames(prop)) out.add(base + prop.getName() + "=" + v);
                } else if (hit.isEmpty()) {
                    for (net.minecraft.world.level.block.state.properties.Property<?> prop : all) {
                        if (!used.contains(prop.getName())) out.add(base + prop.getName() + "=");
                    }
                } else {
                    for (net.minecraft.world.level.block.state.properties.Property<?> prop : hit) {
                        out.add(base + prop.getName() + "=");
                    }
                }
                return out;
            }

            net.minecraft.world.level.block.state.properties.Property<?> prop = findProperty(all, name);
            if (prop == null) {
                for (net.minecraft.world.level.block.state.properties.Property<?> p2 : all) {
                    if (!used.contains(p2.getName())) out.add(base + p2.getName() + "=");
                }
                return out;
            }
            String valuePrefix = kv[1].toLowerCase();
            List<String> values = valueNames(prop);
            List<String> hits = new ArrayList<>();
            for (String v : values) if (v.startsWith(valuePrefix)) hits.add(v);

            if (hits.isEmpty()) {
                for (String v : values) out.add(base + prop.getName() + "=" + v);
                return out;
            }
            if (hits.size() == 1 && hits.get(0).equals(valuePrefix)) {
                String curr = base + prop.getName() + "=" + valuePrefix;
                out.add(curr + "]");
                if (hits.size() < values.size()) out.add(curr + ",");
                return out;
            }
            for (String v : hits) out.add(base + prop.getName() + "=" + v);
            return out;
        }
        return out;
    }

    private static net.minecraft.world.level.block.state.properties.Property<?> findProperty(
            List<net.minecraft.world.level.block.state.properties.Property<?>> list, String name) {
        for (net.minecraft.world.level.block.state.properties.Property<?> p : list) {
            if (p.getName().equals(name)) return p;
        }
        return null;
    }

    private static List<String> valueNames(net.minecraft.world.level.block.state.properties.Property<?> prop) {
        List<String> out = new ArrayList<>();
        for (Object value : prop.getPossibleValues()) {
            @SuppressWarnings({"rawtypes", "unchecked"})
            String name = ((net.minecraft.world.level.block.state.properties.Property) prop).getName((Comparable) value);
            out.add(name.toLowerCase());
        }
        return out;
    }

    private static net.minecraft.world.level.block.state.BlockState stateOf(String id) {
        try {
            net.minecraft.resources.ResourceLocation rl = id.contains(":")
                    ? new net.minecraft.resources.ResourceLocation(id)
                    : new net.minecraft.resources.ResourceLocation("minecraft", id);
            return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(rl).defaultBlockState();
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean hasProperties(String id) {
        net.minecraft.world.level.block.state.BlockState state = stateOf(id);
        return state != null && !state.getProperties().isEmpty();
    }

    /** 注册表里全部方块 ID（去掉 minecraft: 前缀，和手打 //set 的习惯一致）。 */
    public static List<String> suggestBlockIds() {
        List<String> ids = new ArrayList<>();
        try {
            for (net.minecraft.resources.ResourceLocation rl
                    : net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet()) {
                ids.add(rl.getNamespace().equals("minecraft") ? rl.getPath() : rl.toString());
            }
            Collections.sort(ids);
        } catch (Exception ignored) {
        }
        return ids;
    }

    // ================= 输出 =================

    /**
     * 可点击的聊天按钮：点一下把指令填进输入框。
     *
     * <p>为什么不用 RUN_COMMAND：1.20.1 的 {@code Screen} 会把值去掉首个斜杠后交给
     * {@code sendUnsignedCommand}——无参数时它绕过客户端指令表直发服务端（服务端返回未知命令），
     * 有参数时直接返回 false 并只记日志，客户端指令永远执行不到。SUGGEST_COMMAND 则只是填入，安全可靠。</p>
     */
    private static net.minecraft.network.chat.MutableComponent clickable(String label, String command,
                                                                        net.minecraft.ChatFormatting color,
                                                                        String hover) {
        return Component.literal(label).withStyle(style -> style
                .withColor(color)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                        net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, command))
                .withHoverEvent(new net.minecraft.network.chat.HoverEvent(
                        net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT, Component.literal(hover))));
    }

    private static void tip(Minecraft mc, String text) {
        if (mc.player == null) return;
        for (String line : text.split("\n")) {
            mc.player.displayClientMessage(Component.literal(line)
                    .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), false);
        }
    }
}
