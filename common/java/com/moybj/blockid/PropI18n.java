package com.moybj.blockid;

import net.minecraft.client.resources.language.I18n;

/**
 * 方块状态属性名 / 取值的本地化显示。
 *
 * <p>翻译键约定：{@code gui.block_id.prop.<属性名>} 与 {@code gui.block_id.value.<取值>}，
 * 语言文件里缺键时回退显示原始英文键名（I18n 缺键返回键本身，据此判断）。</p>
 */
public final class PropI18n {
    private PropI18n() {
    }

    /** 取当前语言的任意翻译文本（缺键时返回键本身）。 */
    public static String text(String key) {
        return I18n.get(key);
    }

    /** 带格式化参数的翻译文本：语言值里用 %s / %d 占位，由 I18n 按参数顺序填充。 */
    public static String text(String key, Object... args) {
        return I18n.get(key, args);
    }

    /** 属性显示名：如 facing → 朝向；无翻译时原样返回属性名。 */
    public static String propName(String name) {
        String key = "gui.block_id.prop." + name;
        String t = I18n.get(key);
        return t.equals(key) ? name : t;
    }

    /** 属性取值显示名：如 north → 北；无翻译时原样返回取值。 */
    public static String propValue(String value) {
        String key = "gui.block_id.value." + value;
        String t = I18n.get(key);
        return t.equals(key) ? value : t;
    }
}
