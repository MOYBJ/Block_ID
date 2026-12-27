package com.moybj.blockid;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * WorldEdit 软依赖集成（1.19.2 变体）：本版本没有可用的客户端指令发送接口，
 * 只把指令写入剪贴板并提示玩家手动粘贴执行。
 */
public class WorldEditIntegration {

    /** 运行时判断是否安装了 WorldEdit（软依赖）。 */
    public static boolean isWorldEditLoaded() {
        try {
            return Platform.isModLoaded("worldedit");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void copySetCommand(String blockId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String command = "//set " + blockId;
        mc.keyboardHandler.setClipboard(command);
        tip(mc, command);
    }

    public static void copyReplaceCommand(String mask, String blockId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String command = "//replace " + mask + " " + blockId;
        mc.keyboardHandler.setClipboard(command);
        tip(mc, command);
    }

    /**
     * 直接执行/复制一条完整指令（已含 //set 或 //replace）。
     * 预览框允许玩家自己改指令，所以这里以传入的整条文本为准。
     */
    public static void runFullCommand(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.keyboardHandler.setClipboard(command);
        tip(mc, command);
    }

    private static void tip(Minecraft mc, String command) {
        if (isWorldEditLoaded()) {
            mc.player.displayClientMessage(Component.translatable("gui.block_id.msg.command_copied", command), true);
        } else {
            mc.player.displayClientMessage(
                    Component.translatable("gui.block_id.msg.command_copied_no_we", command), true);
        }
    }
}
