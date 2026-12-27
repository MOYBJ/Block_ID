package com.moybj.blockid;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * WorldEdit 软依赖集成（1.20.1 变体）：检测到 WorldEdit 时直接发送指令，
 * 省去手动按 T 再 Ctrl+V 粘贴的步骤。指令始终会先写入剪贴板，
 * 即使发送失败玩家仍可手动粘贴执行。
 *
 * <p>1.19.2 没有可用的客户端发送接口，使用仅复制的 {@code WorldEditIntegration}
 * 基准变体（common 里的无后缀版本本应是它，但此类在四个项目里全部按版本
 * 变体分发，故无基准文件）。</p>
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
        if (isWorldEditLoaded()) {
            runCommand(mc, command);
            mc.player.displayClientMessage(Component.translatable("gui.block_id.msg.command_executed", command), true);
        } else {
            mc.player.displayClientMessage(Component.translatable("gui.block_id.msg.command_copied_no_we", command), true);
        }
    }

    public static void copyReplaceCommand(String mask, String blockId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String command = "//replace " + mask + " " + blockId;
        mc.keyboardHandler.setClipboard(command);
        if (isWorldEditLoaded()) {
            runCommand(mc, command);
            mc.player.displayClientMessage(Component.translatable("gui.block_id.msg.command_executed", command), true);
        } else {
            mc.player.displayClientMessage(Component.translatable("gui.block_id.msg.command_copied_no_we", command), true);
        }
    }

    /**
     * 直接执行/复制一条完整指令（已含 //set 或 //replace）。
     * 预览框允许玩家自己改指令，所以这里以传入的整条文本为准。
     */
    public static void runFullCommand(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (isWorldEditLoaded()) {
            runCommand(mc, command);
            mc.player.displayClientMessage(Component.translatable("gui.block_id.msg.command_executed", command), true);
        } else {
            mc.player.displayClientMessage(
                    Component.translatable("gui.block_id.msg.command_copied_no_we", command), true);
        }
    }

    /**
     * 检测到 WorldEdit 时直接发送指令。发送失败不影响使用：指令已在剪贴板中。
     */
    private static void runCommand(Minecraft mc, String command) {
        try {
            if (mc.getConnection() != null) {
                mc.getConnection().sendCommand(command.startsWith("/") ? command.substring(1) : command);
            }
        } catch (Throwable ignored) {
        }
    }
}
