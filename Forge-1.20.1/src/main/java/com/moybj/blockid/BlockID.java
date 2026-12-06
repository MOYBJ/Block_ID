package com.moybj.blockid;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

@Mod(BlockID.MOD_ID)
public class BlockID {
    public static final String MOD_ID = "block_id";
    public static final KeyMapping OPEN_GUI_KEY = new KeyMapping(
            "key.block_id.open_gui",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            "key.categories.block_id"
    );
    // 复制键默认 H：C 为整合包高频冲突键，改用 H 降低冲突概率
    public static final KeyMapping COPY_ID_KEY = new KeyMapping(
            "key.block_id.copy_id",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            "key.categories.block_id"
    );

    public BlockID() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::clientSetup);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::registerKeys);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void clientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ConfigManager.init();
            FavoritesManager.init();
            HistoryManager.init();
        });
    }

    private void registerKeys(final RegisterKeyMappingsEvent event) {
        event.register(OPEN_GUI_KEY);
        event.register(COPY_ID_KEY);
    }

    /**
     * 注册客户端指令。字面量带一个前导斜杠：「//command」进客户端指令表时变成「/command」，
     * 这样才拦得住。指令名全小写（社区/Brigadier 命名惯例），只注册这一种写法。
     */
    @SubscribeEvent
    public void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(buildCommand("/command"));
    }

    /**
     * 指令树。设置指令拆成「WE 指令名 + 参数」两个节点，
     * 补全才能像 WorldEdit 一样只针对当前位置展开。
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack>
    buildCommand(String root) {
        var seq = com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, CommandSet.MAX_ENTRIES);
        var word = com.mojang.brigadier.arguments.StringArgumentType.word();
        var rest = com.mojang.brigadier.arguments.StringArgumentType.greedyString();
        var weSuggest = (com.mojang.brigadier.suggestion.SuggestionProvider<net.minecraft.commands.CommandSourceStack>)
                (ctx, b) -> {
                    for (String v : ChatCommands.suggestWe(b.getRemaining())) b.suggest(v);
                    return b.buildFuture();
                };
        var restSuggest = (com.mojang.brigadier.suggestion.SuggestionProvider<net.minecraft.commands.CommandSourceStack>)
                (ctx, b) -> {
                    String we = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd");
                    for (String v : ChatCommands.suggestArgs(we, b.getRemaining())) b.suggest(v);
                    return b.buildFuture();
                };
        return net.minecraft.commands.Commands.literal(root)
                .executes(ctx -> { ChatCommands.handleArgs(""); return 1; })
                .then(net.minecraft.commands.Commands.literal("set")
                        .then(net.minecraft.commands.Commands.argument("index", seq)
                                .then(net.minecraft.commands.Commands.argument("wecmd", word).suggests(weSuggest)
                                        .executes(ctx -> {
                                            ChatCommands.handleArgs("set "
                                                    + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd"));
                                            return 1;
                                        })
                                        .then(net.minecraft.commands.Commands.argument("args", rest).suggests(restSuggest)
                                                .executes(ctx -> {
                                                    ChatCommands.handleArgs("set "
                                                            + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd") + " "
                                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "args"));
                                                    return 1;
                                                })))))
                .then(net.minecraft.commands.Commands.literal("start").executes(ctx -> { ChatCommands.handleArgs("start"); return 1; }))
                .then(net.minecraft.commands.Commands.literal("confirm").executes(ctx -> { ChatCommands.handleArgs("confirm"); return 1; }))
                .then(net.minecraft.commands.Commands.literal("stop").executes(ctx -> { ChatCommands.handleArgs("stop"); return 1; }))
                .then(net.minecraft.commands.Commands.literal("list").executes(ctx -> { ChatCommands.handleArgs("list"); return 1; }))
                .then(net.minecraft.commands.Commands.literal("clear").executes(ctx -> { ChatCommands.handleArgs("clear"); return 1; }))
                .then(net.minecraft.commands.Commands.literal("time")
                        .then(net.minecraft.commands.Commands.argument("seconds", seq)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs("time " + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "seconds"));
                                    return 1;
                                })))
                .then(net.minecraft.commands.Commands.literal("remove")
                        .then(net.minecraft.commands.Commands.argument("index", seq)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs("remove " + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index"));
                                    return 1;
                                })))
                .then(net.minecraft.commands.Commands.literal("add")
                        .then(net.minecraft.commands.Commands.argument("wecmd", word).suggests(weSuggest)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs("add "
                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd"));
                                    return 1;
                                })
                                .then(net.minecraft.commands.Commands.argument("args", rest).suggests(restSuggest)
                                        .executes(ctx -> {
                                            ChatCommands.handleArgs("add "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "args"));
                                            return 1;
                                        }))))
                // 裸序号缩写：//command 1 set stone（等价于 set）
                .then(net.minecraft.commands.Commands.argument("index", seq)
                        .then(net.minecraft.commands.Commands.argument("wecmd", word).suggests(weSuggest)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs(
                                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd"));
                                    return 1;
                                })
                                .then(net.minecraft.commands.Commands.argument("args", rest).suggests(restSuggest)
                                        .executes(ctx -> {
                                            ChatCommands.handleArgs(
                                                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "args"));
                                            return 1;
                                        }))));
    }


    /** 读 //size 的回包，用来估算选区体积。 */
    @SubscribeEvent
    public void onChatReceived(ClientChatReceivedEvent event) {
        ChatCommands.onReceiveMessage(event.getMessage().getString());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Minecraft mc = Minecraft.getInstance();
            if (OPEN_GUI_KEY.consumeClick()) {
                mc.setScreen(new BlockIdScreen());
            }
            if (COPY_ID_KEY.consumeClick() && mc.player != null && mc.level != null) {
                CopyIdHandler.copyBlockId();
            }
            ChatCommands.tick(mc);
        }
    }
}