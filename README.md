# Block ID

Minecraft 方块 ID 管理与 WorldEdit 指令生成客户端模组。
打中文，出方块——搜索、复制、生成指令，全程不离游戏。

支持 **Minecraft 1.20.1 / 1.19.2** × **Forge / Fabric** 四个版本。

> 当前源码版本：**2.1.6-Beta**（测试中）；最新正式版：**2.1.5-Release**（2026-12-06）

## 功能

- 🎯 **方块 ID 快速复制**：多选方块，逗号分隔输出
- ⚡ **WorldEdit 指令生成**：`//set` / `//walls` / `//faces` / `//overlay` / `//replace`，界面内下拉切换
- 🔧 **方块状态可视化设置**：朝向、半层、含水、铰链侧……点选即可
- 📊 **放置比例**：相对权重直接填 1–100，输入多少就是多少（全部为 100 时输出等概率随机，不带百分比）
- 📝 **预览框**：底部实时显示将输出的指令 / ID，可直接修改；输出前自动校验并给出具体原因
- 🔍 **智能搜索**：中文名 / 英文 ID / 全拼 / 首字母；支持多音字（`shanchangyan` 搜「闪长岩」）与 `#标签`（`#planks`）
- 🧱 **NBT 放行**：`minecraft:chest{Items:[...]}` 这类带 NBT 的方块原样交给 WorldEdit
- ⭐ **收藏夹**：星标收藏；多分组管理 + JSON 导入导出分享（1.20.1）
- 📋 **历史记录**：最近 50 条复制记录，点击重复制（Fabric 1.19.2 无）
- 🧩 **指令集 `//command`**（仅 1.20.1）：存一串 WorldEdit 指令按设定间隔依次执行，大选区两步确认，Tab 补全对齐 WorldEdit
- ▶ **WorldEdit 直接执行**（仅 1.20.1）：检测到 WorldEdit 时生成的指令直接发送（仍会先写入剪贴板）
- 🎨 **界面贴图化**：面板与按钮为 PNG 九宫格，资源包同名覆盖即可换肤，见 [换肤说明.md](换肤说明.md)
- 🌍 **9 种语言**：zh_cn / zh_tw / en_us / de_de / es_mx / fr_fr / ja_jp / pt_br / ru_ru

## 版本与支持

| 加载器 | Minecraft | 版本 | 说明 |
|---|---|---|---|
| Forge | 1.20.1 | 2.1.6-Beta | 完整功能 |
| Fabric | 1.20.1 | 2.1.6-Beta | 完整功能（需 Fabric API） |
| Forge | 1.19.2 | 2.1.6-Beta | 无 `//command`；收藏夹单一列表；指令仅复制到剪贴板 |
| Fabric | 1.19.2 | 2.1.6-Beta | 无 `//command`、无历史记录界面、列表不分页；指令仅复制到剪贴板 |

- 最新正式版：**2.1.5-Release**（2026-12-06）
- 1.19.2 没有发送指令的接口：WorldEdit 指令只复制到剪贴板，需手动粘贴；`//command` 指令集仅 1.20.1 提供

## 使用

- 按 **G** 打开管理界面
- 按 **H** 复制手持方块 ID（手持物不是方块时会提示）
- 界面内：左栏选方块 → 中栏收藏 / 历史 → 右栏调状态与比例 → 底部预览框确认后复制 / 执行

## 前置

- 必需：无（Fabric 版需要 Fabric API）
- 可选：WorldEdit —— 1.20.1 检测到后直接发送生成的指令；未安装时复制到剪贴板，功能不受影响

## 项目结构

```
├── Forge-1.20.1/     # Forge 1.20.1
├── Forge-1.19.2/     # Forge 1.19.2
├── Fabric-1.20.1/    # Fabric 1.20.1
├── Fabric-1.19.2/    # Fabric 1.19.2
├── common/           # 共享源码与语言文件（唯一来源，loader 无关）
│   ├── java/         #   同名类有版本差异时用 X.1.20.1.java / X.1.19.2.java 变体
│   └── resources/    #   9 种语言文件
├── sync_common.py    # 把 common/ 铺到四个项目（--check 只比对）
├── sync_opensource.py
├── 换肤说明.md
└── .github/workflows/build.yml
```

## 从源码构建

需要 JDK 17（Gradle 8.8）。

```bash
cd Forge-1.20.1        # 或 Forge-1.19.2 / Fabric-1.20.1 / Fabric-1.19.2
./gradlew build -x test
```

- 改了 `common/` 里的文件后先跑 `python sync_common.py` 再构建
- 产物在 `build/libs/Block_ID-<loader>-<版本>.jar`
- 中文 Windows 注意：构建脚本已固定 UTF-8（Forge `filteringCharset`、Fabric `-Dfile.encoding=UTF-8`），不要删掉

## 链接

- 官网：https://moybj.github.io/Block-ID-Website/
- 更新日志：https://moybj.github.io/Block-ID-Website/changelog.html
- Modrinth：https://modrinth.com/mod/block_id
- CurseForge：https://www.curseforge.com/minecraft/mc-mods/block-id
- QQ 群：1121599701（测试版 / 抢先体验）

## 协议

自定义源码可见协议：允许查看、学习、个人修改与转发原始版本；禁止修改后二次发布与商用。详见 [LICENSE](LICENSE)。
