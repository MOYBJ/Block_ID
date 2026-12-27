package com.moybj.blockid;

import java.util.ArrayList;
import java.util.List;

public class FavoritesManager {
    /** 「默认收藏」。用转义写法避免源码/编译编码不一致时被写坏。 */
    public static final String DEFAULT_GROUP_NAME = "\u9ED8\u8BA4\u6536\u85CF";

    public static class FavoriteGroup {
        public String name;
        public List<String> blockIds = new ArrayList<>();

        public FavoriteGroup() {}

        public FavoriteGroup(String name) {
            this.name = name;
        }
    }

    private static List<FavoriteGroup> groups = new ArrayList<>();
    private static int currentGroupIndex = 0;

    public static void init() {
        groups = ConfigManager.getFavoriteGroups();
        if (groups.isEmpty()) {
            groups.add(new FavoriteGroup(DEFAULT_GROUP_NAME));
            ConfigManager.setFavoriteGroups(groups);
        }
    }

    public static List<FavoriteGroup> getGroups() {
        if (groups.isEmpty()) init();
        return groups;
    }

    public static FavoriteGroup getCurrentGroup() {
        if (groups.isEmpty()) init();
        if (currentGroupIndex >= groups.size()) currentGroupIndex = 0;
        return groups.get(currentGroupIndex);
    }

    public static int getCurrentGroupIndex() {
        return currentGroupIndex;
    }

    public static void setCurrentGroupIndex(int index) {
        if (index >= 0 && index < groups.size()) {
            currentGroupIndex = index;
        }
    }

    public static void addBlock(String blockId) {
        FavoriteGroup group = getCurrentGroup();
        if (!group.blockIds.contains(blockId)) {
            group.blockIds.add(blockId);
            ConfigManager.setFavoriteGroups(groups);
        }
    }

    public static void removeBlock(String blockId) {
        FavoriteGroup group = getCurrentGroup();
        group.blockIds.remove(blockId);
        ConfigManager.setFavoriteGroups(groups);
    }

    public static boolean isInCurrentGroup(String blockId) {
        return getCurrentGroup().blockIds.contains(blockId);
    }

    public static void addGroup(String name) {
        groups.add(new FavoriteGroup(name));
        currentGroupIndex = groups.size() - 1;
        ConfigManager.setFavoriteGroups(groups);
    }

    public static void removeGroup(int index) {
        if (index >= 0 && index < groups.size() && groups.size() > 1) {
            groups.remove(index);
            if (currentGroupIndex >= groups.size()) currentGroupIndex = groups.size() - 1;
            ConfigManager.setFavoriteGroups(groups);
        }
    }

    public static void renameGroup(int index, String newName) {
        if (index >= 0 && index < groups.size()) {
            groups.get(index).name = newName;
            ConfigManager.setFavoriteGroups(groups);
        }
    }

    public static List<String> getCurrentBlocks() {
        return new ArrayList<>(getCurrentGroup().blockIds);
    }
    /** 把全部收藏组导出成 JSON 字符串（用于分享）。 */
    public static String exportJson() {
        com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
        for (FavoriteGroup g : groups) {
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("name", g.name);
            com.google.gson.JsonArray bs = new com.google.gson.JsonArray();
            for (String id : g.blockIds) bs.add(id);
            o.add("blocks", bs);
            arr.add(o);
        }
        return arr.toString();
    }

    /**
     * 导入收藏组 JSON。{@code merge} 为 true 时追加为新组，false 时替换全部。
     * 返回导入的组数；内容无效返回 -1。
     */
    public static int importJson(String json, boolean merge) {
        try {
            com.google.gson.JsonArray arr = com.google.gson.JsonParser.parseString(json).getAsJsonArray();
            List<FavoriteGroup> imported = new ArrayList<>();
            for (com.google.gson.JsonElement el : arr) {
                com.google.gson.JsonObject o = el.getAsJsonObject();
                FavoriteGroup g = new FavoriteGroup(o.has("name") && !o.get("name").getAsString().isEmpty()
                        ? o.get("name").getAsString() : PropI18n.text("gui.block_id.group.imported"));
                if (o.has("blocks") && o.get("blocks").isJsonArray()) {
                    for (com.google.gson.JsonElement b : o.get("blocks").getAsJsonArray()) {
                        g.blockIds.add(b.getAsString());
                    }
                }
                imported.add(g);
            }
            if (imported.isEmpty()) return -1;
            if (merge) {
                groups.addAll(imported);
                currentGroupIndex = groups.size() - imported.size();
            } else {
                groups.clear();
                groups.addAll(imported);
                currentGroupIndex = 0;
            }
            ConfigManager.setFavoriteGroups(groups);
            return imported.size();
        } catch (Exception e) {
            return -1;
        }
    }
}