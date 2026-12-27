package com.moybj.blockid;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

public class CopyIdHandler {
    public static void copyBlockId() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (stack != null && stack.getItem() instanceof BlockItem blockItem) {
            String id = BuiltInRegistries.BLOCK.getKey(blockItem.getBlock()).toString();
            mc.keyboardHandler.setClipboard(id);
            Component message = Component.literal("【Block_ID】").withStyle(ChatFormatting.DARK_GREEN)
                    .append(Component.translatable("gui.block_id.msg.copy_id_done", id).withStyle(ChatFormatting.DARK_GREEN));
            mc.player.displayClientMessage(message, true);
        } else {
            mc.player.displayClientMessage(Component.literal("【Block_ID】").withStyle(ChatFormatting.DARK_RED)
                    .append(Component.translatable("gui.block_id.msg.not_a_block").withStyle(ChatFormatting.DARK_RED)), true);
        }
    }
}