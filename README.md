# 元质工艺 / Archessential Craft

适用于 Minecraft 1.20.1、Forge 47.4.28、Java 17。模组 ID 为 `archessential`，Java 包名为 `io.github.SanWhite0.archessential`。

当前版本为 0.5.1。本次使用 Plixel 与 Aseprite 重绘三种金属合金锭，见[材质记录](docs/Plixel合金材质记录.md)。创造模式下可在“元质工艺”独立分页找到模组物品、有效元质和药剂变体，以及魔法研习手册。本版重做物品和炼金设备美术；炼金坩埚不再打开 GUI，直接右键投料和装瓶；元质瓶与普通原料放在同一材料区，剩余元质和空瓶返还输出。蒸馏器使用原版熔炉燃料逻辑。已具备三种合金、七种实际药剂、复方与剂型转换和基础炼金研究进度，火蜥蜴药剂包含原版抗火。操作与验证边界见[炼金学 0.5.0 使用与验收](docs/炼金学0.5.0使用与验收.md)。反应堆和现代魔力工厂按照设计分期留到后续。

首个对外测试版发布前的待办统一记录在[正式整改清单](docs/首个测试版发布前整改清单.md)（其表格记录核查至 0.4.2）；本轮美术与实机验证增量记录在 [0.5.0 更新说明](docs/versions/0.5.0.md)。产品交付职责及美术标准见[产品交付与美术规范](docs/产品交付与美术规范.md)。

魔法研习手册使用 **Patchouli 1.20.1-85-FORGE**。开发运行配置会通过 Gradle 加载；将模组 JAR 放入普通游戏实例时，也需要同时安装该版本或兼容版本的 Patchouli。

## 在 IntelliJ IDEA 中打开

1. 将本文件所在文件夹作为 Gradle 项目打开。
2. 安装 JDK 17，将 Project SDK 和 Gradle JVM 都设为该 JDK。作者工作站也可使用 `.toolchains/jdk-17.0.21+9`，该目录不会提交。
3. 等待 Gradle 同步完成，使用生成的 `runClient` 配置进行游戏内测试。

## 远程协作与代码交接

代码仓库：[Campfire-Dev-Team/Archessential-Craft](https://github.com/Campfire-Dev-Team/Archessential-Craft)；[CI 运行记录](https://github.com/Campfire-Dev-Team/Archessential-Craft/actions/workflows/ci.yml)。

```bash
git clone https://github.com/Campfire-Dev-Team/Archessential-Craft.git
cd Archessential-Craft
```

接手开发先读 [开发交接](docs/开发交接.md) 和 [贡献流程](CONTRIBUTING.md)。克隆仓库后只需 Java 17；资源静态检查另需 Python 3.11。美术源文件副本在 `art_sources/`，正常构建无需安装美术软件或 MCP。

GitHub Actions 的 `CI` 工作流在 `main` 推送、Pull Request、`v*` 标签和手动触发时运行：资源检查 → 构建 → 18 项 Forge GameTest → 上传 JAR 和同版本更新说明。标签必须等于 `v` 加 `mod_version`；通过后创建草稿 Release，由负责人确认发布。远程执行结果以 Actions 页面为准。

通用命令为 `gradlew.bat build runGameTestServer`（Windows）或 `bash gradlew build runGameTestServer`（Linux/macOS）。

项目代码采用 [MIT 许可](LICENSE)，构建 JAR 内包含许可文本。第三方组件与素材遵循各自许可，详见 [美术来源](src/main/resources/ART_CREDITS.txt)；`LICENSE.txt` 保留原 Forge MDK 的许可说明。

## 构建命令（PowerShell）

```powershell
.\gradlew17.ps1 genIntellijRuns
.\gradlew17.ps1 build
.\gradlew17.ps1 runClient
.\gradlew17.ps1 runServer
```

构建产物位于 `build/libs`。本地 JDK、Gradle 缓存和运行目录不纳入 Git；客户端视觉测试使用隔离的 `run-visual` 文件夹，服务端及自动测试使用各自运行目录。

## 基础学与美术需求

新增内容的分类与后续需求见 [基础学实现与美术需求](docs/基础学实现与美术需求.md)。Aseprite 与 Blockbench 源文件副本在 `art_sources/v050`，三种合金源文件在 `art_sources/plixel-alloys-20261215`，导出资源已接入工程。需要从源文件重新导出贴图时使用 `tools/export_reviewed_art_v050.py`，不要用一次性脚本直接覆盖已验收素材；研究台和魔力 HUD 仍待单独重做。

魔法透镜右键报告当前区块魔力相对标准值的高低；左上角魔力条的固定长度显示当前值与上限。不同区块的魔力值由世界种子、维度和区块坐标稳定生成。默认区块魔力 0、50、75、100、125、150、200 对应每秒回复 5、8、9、10、15、20、30 点；服务器可在 `archessential-server.toml` 调整。秘银矿在主世界深板岩层生成，钻石级镐挖掘掉落 1～2 个粗秘银，粗秘银仅能在高炉熔炼。魔法研习手册以书、纸、羽毛和紫水晶碎片合成。

当前玩法基线、学科推进和代码边界见 [模组框架设计](docs/模组框架设计.md)；炼金设备曲线、魔法合金、实用药剂、反应堆与工厂化细节见 [炼金学与自动化设计](docs/炼金学与自动化设计.md)。物品元质定义位于 `src/main/resources/data/archessential/item_aspects/`，模组包可以覆盖或增加数据包条目。

## 版本更新说明

每次修改 `gradle.properties` 中的 `mod_version` 时，在 `docs/versions` 新建同名 Markdown 文件。说明采用中文在前、英文在后，写清新增内容、调整、修复及已知限制。执行 `build` 时，Gradle 会检查该文件，并在 `build/libs` 生成与 JAR 同版本的发布说明。当前版本说明见 [0.5.1.md](docs/versions/0.5.1.md)。

## 实验性研究台

制作并放置研究台，右键打开界面。左侧放入研究物品；中间下方分别放入纸、羽毛和墨囊，三种材料必须同时齐备。点击“开始”，记住短暂显示的三个数字，再按顺序点击对应按钮。点错后可重新开始，材料不消耗；完成后消耗研究物、纸、羽毛和墨囊各 1 个，在右侧生成研究笔记。手持研究笔记右键可获得 1 级经验，并消耗 1 本。

研究台目前使用原版材质拼成的临时模型。先前的 Blockbench 导出文件缺少贴图且含有无效 Java 标识符，暂未接入工程。

Forge 文档：https://docs.minecraftforge.net/en/1.20.1/

---

## English

Archessential Craft is a Forge mod project for Minecraft 1.20.1. It uses Java 17, mod ID `archessential`, and package `io.github.SanWhite0.archessential`. Patchouli 1.20.1-85-FORGE is required for the Magic Study Guide.

Open this folder as a Gradle project in IntelliJ IDEA. Set both Project SDK and Gradle JVM to an installed JDK 17. The project-local JDK is optional and is not included in the repository. Run `.\gradlew17.ps1 build` to produce the mod JAR and matching release notes in `build/libs`.

For each new `mod_version`, add `docs/versions/<version>.md` before building. Version 0.4.0 implements the first playable alchemy chain, three alloy materials, seven elixirs, potion blending, sided automation and basic research progression. Reactors, modern factories and combat gear remain later phases. Run `.\gradlew17.ps1 runGameTestServer` for in-game automated regression tests.
