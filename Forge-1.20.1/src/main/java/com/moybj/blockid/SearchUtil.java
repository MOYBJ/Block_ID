package com.moybj.blockid;

import com.github.promeg.pinyinhelper.Pinyin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 搜索纯逻辑：查询归一化、拼音候选、命中判断。
 *
 * <p>四个版本共用同一份实现（loader 无关，只用 TinyPinyin）。
 * 需要 MC 的方块名解析留在 {@code BlockIdScreen} 里，这里只做字符串处理。</p>
 */
public final class SearchUtil {

    private SearchUtil() {
    }

    /**
     * 归一化查询与候选文本：转小写、去空格/下划线/连字符、去标点，
     * 并把全角字符折成半角。
     *
     * <p>这样「石 头」「石头，」「ｓｔｏｎｅ」都能当正常输入用。</p>
     */
    public static String normalize(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u3000' || Character.isWhitespace(c)) continue;      // 含全角空格
            if (c >= '\uFF01' && c <= '\uFF5E') c = (char) (c - 0xFEE0);    // 全角 → 半角
            if (c == '_' || c == '-' || c == '\u00B7') continue;
            if (isPunctuation(c)) continue;
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    private static boolean isPunctuation(char c) {
        if (c >= '\u3001' && c <= '\u3003') return true;   // 、。〃
        if (c >= '\u3008' && c <= '\u3011') return true;   // 〈〉《》「」『』【】
        if (c >= '\u3014' && c <= '\u301F') return true;
        if (c >= '\uFF01' && c <= '\uFF0F') return true;   // 已折半角，兜底
        if (c >= '\uFF1A' && c <= '\uFF20') return true;
        if (c >= '\uFF3B' && c <= '\uFF40') return true;
        if (c >= '\uFF5B' && c <= '\uFF65') return true;
        if (c == '。' || c == '，' || c == '！' || c == '？' || c == '；' || c == '：'
                || c == '「' || c == '」' || c == '『' || c == '』' || c == '（' || c == '）') return true;
        // 半角标点里保留 : 与 #，它们是方块 ID / 标签的正常写法
        if (c == ':' || c == '#') return false;
        return c < 128 && !Character.isLetterOrDigit(c);
    }

    /** 取一串汉字的拼音；{@code initialOnly} 为真时只取每个字的首字母。非汉字原样保留。 */
    public static String pinyin(String chinese, boolean useUmlautAlias, boolean initialOnly) {
        if (chinese == null || chinese.isEmpty()) return "";
        StringBuilder builder = new StringBuilder(chinese.length());
        for (char c : chinese.toCharArray()) {
            String py = singleCharPinyin(c);
            if (py == null) {
                builder.append(c);
                continue;
            }
            if (useUmlautAlias) py = py.replace('v', 'u');
            builder.append(initialOnly ? py.charAt(0) : py);
        }
        return builder.toString();
    }

    /** 取单个汉字的拼音（小写、无声调）；非汉字返回 null。ü 记作 v。 */
    public static String singleCharPinyin(char c) {
        if (c < '\u4e00' || c > '\u9fa5') return null;
        String py = Pinyin.toPinyin(c);
        if (py == null || py.isEmpty()) return null;
        return py.toLowerCase(Locale.ROOT);
    }

    /**
     * 多音字表：拼音库只给一个「首选读音」，方块名里常见的异读需要在这里补。
     * 只影响搜索，不改变显示。新增条目请按「字 + 各读音（小写、v 表示 ü）写在数组里」。
     */
    private static final Map<Character, String[]> POLYPHONES = new HashMap<>();

    static {
        poly('长', "zhang", "chang");
        poly('重', "zhong", "chong");
        poly('壳', "qiao", "ke");
        poly('薄', "bo", "bao");
        poly('藏', "zang", "cang");
        poly('率', "lv", "shuai");
        poly('露', "lu", "lou");
        poly('落', "luo", "la", "lao");
        poly('系', "xi", "ji");
        poly('石', "shi", "dan");
        poly('行', "xing", "hang");
        poly('都', "dou", "du");
        poly('还', "huan", "hai");
        poly('转', "zhuan", "zhuai");
        poly('着', "zhe", "zhuo", "zhao");
        poly('解', "jie", "xie");
        poly('给', "gei", "ji");
        poly('便', "bian", "pian");
        poly('角', "jiao", "jue");
        poly('觉', "jue", "jiao");
        poly('卷', "juan", "quan");
        poly('差', "cha", "chai", "ci");
        poly('参', "can", "shen", "cen");
        poly('朝', "chao", "zhao");
        poly('骨', "gu", "gu");
        poly('血', "xue", "xie");
        poly('削', "xiao", "xue");
        poly('卡', "ka", "qia");
        poly('夹', "jia", "ga");
        poly('尾', "wei", "yi");
        poly('巷', "xiang", "hang");
    }

    private static void poly(char c, String... readings) {
        POLYPHONES.put(c, readings);
    }

    /** 单个字的所有读音；非汉字或不在表里时退回拼音库的首选读音。 */
    private static String[] readingsOf(char c) {
        String[] known = POLYPHONES.get(c);
        if (known != null) return known;
        String py = singleCharPinyin(c);
        if (py == null) return new String[]{String.valueOf(c)};
        return new String[]{py};
    }

    /** 组合数上限：避免长名字 + 多个多音字把候选炸开。 */
    private static final int MAX_VARIANTS = 16;

    /**
     * 生成某串汉字的读音候选（多音字会展开成多组合），
     * {@code initialOnly} 为真时每字只取首字母。
     */
    private static List<String> variants(String chinese, boolean initialOnly) {
        if (chinese == null || chinese.isEmpty()) return Collections.emptyList();
        List<String> current = new ArrayList<>();
        current.add("");
        for (char c : chinese.toCharArray()) {
            String[] readings = readingsOf(c);
            List<String> next = new ArrayList<>(current.size() * readings.length);
            for (String prefix : current) {
                for (String reading : readings) {
                    String piece = initialOnly ? reading.substring(0, 1) : reading;
                    next.add(prefix + piece);
                    if (next.size() >= MAX_VARIANTS) break;
                }
                if (next.size() >= MAX_VARIANTS) break;
            }
            current = next;
        }
        return current;
    }

    /**
     * 全拼候选：多音字组合 + ü 的两种输入习惯（lv / lu）。
     * 例如「闪长岩」同时给出 shanzhangyan 与 shanchangyan。
     */
    public static List<String> fullPinyinVariants(String chinese) {
        Set<String> out = new LinkedHashSet<>();
        for (String v : variants(chinese, false)) {
            out.add(v);
            if (v.indexOf('v') >= 0) out.add(v.replace('v', 'u'));
        }
        return new ArrayList<>(out);
    }

    /** 首字母候选，同样覆盖多音字（闪长岩 → szy / scy）。 */
    public static List<String> initialVariants(String chinese) {
        Set<String> out = new LinkedHashSet<>();
        for (String v : variants(chinese, true)) {
            out.add(v);
            if (v.indexOf('v') >= 0) out.add(v.replace('v', 'u'));
        }
        return new ArrayList<>(out);
    }

    /**
     * 判断某个方块是否命中查询。
     *
     * @param cleanQuery 已归一化的查询（{@link #normalize} 的结果）
     * @param displayName 方块显示名（任意大小写）
     * @param blockId    完整 ID，如 {@code minecraft:stone}
     * @param fullPinyins 全拼候选，可为 null
     * @param initials    首字母候选，可为 null
     */
    public static boolean matches(String cleanQuery, String displayName, String blockId,
                                  List<String> fullPinyins, List<String> initials) {
        if (cleanQuery == null || cleanQuery.isEmpty()) return true;

        String id = normalize(blockId);
        if (id.contains(cleanQuery)) return true;
        String idNoNamespace = id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
        if (idNoNamespace.contains(cleanQuery)) return true;

        if (displayName != null && normalize(displayName).contains(cleanQuery)) return true;

        if (fullPinyins != null) {
            for (String py : fullPinyins) {
                if (py != null && py.contains(cleanQuery)) return true;
            }
        }
        if (initials != null) {
            for (String ini : initials) {
                if (ini != null && ini.contains(cleanQuery)) return true;
            }
        }
        return false;
    }
}
