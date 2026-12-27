package com.moybj.blockid;

import java.io.File;

/**
 * 平台适配：把 Forge / Fabric 的加载器 API 差异收敛成一个类，每项目一份实现。
 * common/ 里的共享类只允许调用这里暴露的方法，不允许直接 import 加载器 API。
 */
public final class Platform {
    private Platform() {
    }

    /** 配置目录（Forge: FMLPaths，Fabric: FabricLoader）。 */
    public static File configDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().toFile();
    }

    /** 运行时判断某个模组是否已加载（软依赖检测）。 */
    public static boolean isModLoaded(String modId) {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(modId);
    }
}
