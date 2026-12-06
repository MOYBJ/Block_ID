package com.moybj.blockid;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public class BlockID implements ClientModInitializer {
    public static final String MOD_ID = "block_id";

    
    public static final KeyMapping OPEN_GUI_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.block_id.open_gui",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            "key.categories.block_id"
    ));

    // 复制键默认 H：C 为整合包高频冲突键，改用 H 降低冲突概率
    public static final KeyMapping COPY_ID_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.block_id.copy_id",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            "key.categories.block_id"
    ));

    @Override
    public void onInitializeClient() {
        
        ConfigManager.init();
        FavoritesManager.init();
        HistoryManager.init();

        // 注册客户端指令：字面量带前导斜杠，「//command」才会被客户端指令表接住。
        // 指令名全小写（社区/Brigadier 命名惯例），只注册这一种写法
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(buildCommand("/command")));

        // 读 //size 的回包，用来估算选区体积
        ClientReceiveMessageEvents.GAME.register((message, overlay) ->
                ChatCommands.onReceiveMessage(message.getString()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ChatCommands.tick(client);
            
            while (OPEN_GUI_KEY.consumeClick()) {
                client.setScreen(new BlockIdScreen());
            }
            
            while (COPY_ID_KEY.consumeClick()) {
                CopyIdHandler.copyBlockId();
            }
        });
    }
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<
            net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>
    buildCommand(String root) {
        var seq = com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, CommandSet.MAX_ENTRIES);
        var word = com.mojang.brigadier.arguments.StringArgumentType.word();
        var rest = com.mojang.brigadier.arguments.StringArgumentType.greedyString();
        var weSuggest = (com.mojang.brigadier.suggestion.SuggestionProvider<
                net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>)
                (ctx, b) -> {
                    for (String v : ChatCommands.suggestWe(b.getRemaining())) b.suggest(v);
                    return b.buildFuture();
                };
        var restSuggest = (com.mojang.brigadier.suggestion.SuggestionProvider<
                net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>)
                (ctx, b) -> {
                    String we = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd");
                    for (String v : ChatCommands.suggestArgs(we, b.getRemaining())) b.suggest(v);
                    return b.buildFuture();
                };
        return net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal(root)
                .executes(ctx -> { ChatCommands.handleArgs(""); return 1; })
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("set")
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("index", seq)
                                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("wecmd", word).suggests(weSuggest)
                                        .executes(ctx -> {
                                            ChatCommands.handleArgs("set "
                                                    + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd"));
                                            return 1;
                                        })
                                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("args", rest).suggests(restSuggest)
                                                .executes(ctx -> {
                                                    ChatCommands.handleArgs("set "
                                                            + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd") + " "
                                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "args"));
                                                    return 1;
                                                })))))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("start").executes(ctx -> { ChatCommands.handleArgs("start"); return 1; }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("confirm").executes(ctx -> { ChatCommands.handleArgs("confirm"); return 1; }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("stop").executes(ctx -> { ChatCommands.handleArgs("stop"); return 1; }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("list").executes(ctx -> { ChatCommands.handleArgs("list"); return 1; }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("clear").executes(ctx -> { ChatCommands.handleArgs("clear"); return 1; }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("time")
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("seconds", seq)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs("time " + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "seconds"));
                                    return 1;
                                })))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("remove")
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("index", seq)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs("remove " + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index"));
                                    return 1;
                                })))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("add")
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("wecmd", word).suggests(weSuggest)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs("add "
                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd"));
                                    return 1;
                                })
                                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("args", rest).suggests(restSuggest)
                                        .executes(ctx -> {
                                            ChatCommands.handleArgs("add "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "args"));
                                            return 1;
                                        }))))
                // 裸序号缩写：//command 1 set stone（等价于 set）
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("index", seq)
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("wecmd", word).suggests(weSuggest)
                                .executes(ctx -> {
                                    ChatCommands.handleArgs(
                                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                            + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd"));
                                    return 1;
                                })
                                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("args", rest).suggests(restSuggest)
                                        .executes(ctx -> {
                                            ChatCommands.handleArgs(
                                                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "wecmd") + " "
                                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "args"));
                                            return 1;
                                        }))));
    }

}
