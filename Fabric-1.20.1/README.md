# Block ID

Minecraft 1.20.1 方块ID管理与 WorldEdit 指令生成客户端模组（Fabric 版）。

## 功能

- 🎯 方块ID快速复制（多选，逗号分隔）
- 🎨 界面贴图化：面板与按钮走 PNG 九宫格，资源包覆盖 `assets/block_id/textures/gui/` 即可换肤（见 `换肤说明.md`）
- ⚡ WorldEdit 指令一键生成（`//set`、`//walls`、`//faces`、`//overlay`、`//replace`），界面下拉切换
- 🔧 方块状态属性可视化设置（朝向、半层、含水等）
- 📊 放置比例：相对权重直接填 1–100，输入多少就是多少（全部 100 时输出等概率随机，不带百分比）
- 📝 底部预览框：指令 / ID 实时预览、可直接编辑，输出前自动校验并给出具体原因
- 🔍 智能搜索：中文名 / 英文ID / 全拼 / 首字母，支持多音字（`shanchangyan` 搜「闪长岩」）与 `#标签`（`#planks`）
- 🧱 NBT 放行：`minecraft:chest{Items:[...]}` 这类带 NBT 的方块原样交给 WorldEdit
- 🌍 9 种语言：zh_cn / zh_tw / en_us / de_de / es_mx / fr_fr / ja_jp / pt_br / ru_ru
- ⭐ 收藏夹：星标收藏，多分组管理（新建 / 重命名 / 删除），JSON 导入导出分享
- 📋 历史记录：最近 50 条复制记录，点击重复制
- 🧩 指令集 `//command`（仅 1.20.1）：存一串 WorldEdit 指令按设定间隔依次执行，大选区两步确认，Tab 补全对齐 WorldEdit
- ▶ WorldEdit 直接执行（仅 1.20.1）：检测到 WorldEdit 时生成的指令直接发送执行（仍会先写入剪贴板）

## 版本

当前版本：**2.1.6-Beta**

支持游戏版本：Minecraft 1.20.1
支持加载器：Fabric Loader 0.15+

## 前置模组

- 必需：Fabric API
- 可选：WorldEdit —— 安装后生成的指令会直接发送执行；未安装时指令复制到剪贴板，在聊天栏粘贴即可。

## 使用

- 按 **G** 打开管理界面
- 按 **H** 复制手持方块ID

## 协议

本项目采用自定义源码可见协议：
- ✅ 允许查看、学习、个人修改
- ✅ 允许转发原始版本
- ❌ 禁止修改后二次发布
- ❌ 禁止商用

详见 [LICENSE](LICENSE)。

## 下载

- QQ群：1121599701（测试版 / 抢先体验）
- Modrinth：https://modrinth.com/mod/block_id
- CurseForge：https://www.curseforge.com/minecraft/mc-mods/block-id
- 官网：https://moybj.github.io/Block-ID-Website/
