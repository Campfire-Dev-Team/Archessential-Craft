# 元质工艺 · Archessential Craft

[![CI](https://github.com/Campfire-Dev-Team/Archessential-Craft/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Campfire-Dev-Team/Archessential-Craft/actions/workflows/ci.yml)
[![License: MITNC-1.0](https://img.shields.io/badge/License-MITNC--1.0-red.svg)](LICENSE)
[![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-3c8527.svg)](https://www.minecraft.net/)
[![Forge 47.4.28](https://img.shields.io/badge/Forge-47.4.28-e04e14.svg)](https://files.minecraftforge.net/)
[![Version 0.5.1](https://img.shields.io/badge/version-0.5.1-e6c229.svg)](docs/versions/0.5.1.md)

简体中文 | [English](#english)

**元质工艺**是一个面向 Minecraft 1.20.1 Forge 的炼金与魔法研究模组。观察万物的元质构成，用炼金设备把原料分解成元素与品质，再按配方炼成合金、药剂和其他炼金制品。

> 当前版本 **0.5.1**，仍在开发中，尚未发布对外正式版本。完整变更见 [0.5.1 更新说明](docs/versions/0.5.1.md)。

![物品与炼金设备材质总览](art_sources/v050/asset_review.png)

## 玩法

### 元质与魔力

- 每件物品都有水、火、土、风四种元素，以及活素、流素、定素三种品质的元质。定义位于 `src/main/resources/data/archessential/item_aspects/`，数据包可以覆盖或追加。
- 制作**魔法透镜**后右键，可以查看另一只手中物品的元质；研究过蒸馏后显示精确数值。透镜还会告诉你所在区块的魔力比标准值高、低还是相同，并推进“观察”研究。
- 玩家魔力显示在左上角，默认上限 100；区块魔力由世界种子、维度和区块坐标决定，并影响自然回复速度。默认配置下，区块魔力 0 / 50 / 75 / 100 / 125 / 150 / 200 对应每秒回复 5 / 8 / 9 / 10 / 15 / 20 / 30 点。
- 个人魔力可以通过潜行右键或设备按钮注入转化炉和调和台；回灵剂按最大魔力的比例回复魔力。相关数值在服务端配置 `archessential-server.toml` 中。

### 炼金设备

| 设备 | 作用 | 交互要点 |
| --- | --- | --- |
| 炼金坩埚 | 把原料和可分解流体分解成元质并储存；也可存入任意 Forge 流体（默认 18000 mB），由下方热源加热 | 没有 GUI：右键投料一件、持玻璃瓶装瓶（每次最多 16 点）、空手查看、潜行空手取回；用流体容器右键存取。每 1000 mB 可分解流体算一批，物品优先；不可分解的流体留在罐内，阻止装瓶和分解。普通营火加热稳定；过强热源会累积紊流并喷溅。 |
| 密封元质蒸馏器 | 把元质分离到指定类型并装瓶，使用原版熔炉燃料 | 放入原料、燃料和空瓶；可选目标元质或自动取库存最多者，支持连续装瓶；空桶可被底部漏斗取出。 |
| 炼金转化炉 | 按配方把原料和瓶装元质炼成合金、药剂 | 12 个材料槽、独立催化槽、8 个输出槽；配方消耗并逐 tick 消耗注入的魔力。 |
| 调和台 | 把 1–3 瓶药剂调和成新剂型 | 药剂、空瓶和可选的火药或龙息放进材料区；相同药效不会叠加持续时间或倍率。 |

- 元质瓶是普通物品，占用材料槽；未用完的元质和空瓶会随产物返还，没有隐藏输入缓存。批次中的原料保留在可见槽位并锁定，暂停、满仓等待、存档重载和取消都不会重复扣料。
- 支持漏斗和管道的按面自动化：输入面不会抽走待处理原料，输出面拒绝插入；坩埚的新装瓶通过玩家右键完成。比较器显示加工进度，红石信号会暂停设备（坩埚不支持暂停）。
- 转化炉的催化槽可以放糖、红石或萤石，用来改变产量、持续时间或效果强度；具体配方和用量见游戏内的魔法研习手册。

### 材料、药剂与研究

- **秘银**：秘银矿生成在主世界深板岩层，需要钻石级镐，掉落 1–2 个粗秘银；粗秘银只能在高炉中熔炼成秘银锭。
- **合金**：导魔秘银锭、镇相钢锭、熔心黄铜锭，以及炼金副产物惰性渣。
- **七种药剂**（调和台还能把它们做成喷溅、滞留等剂型或鸡尾酒）：
  - 回灵剂：回复 35% 最大魔力，有 12 秒冷却（默认值，可配置）。
  - 护脉剂：降低带 `archessential:spell` 标签的伤害，当前包含原版 `magic`、`indirect_magic` 和 `dragon_breath`。
  - 净化酊剂：移除一个负面效果。
  - 火蜥蜴药：60 秒原版抗火，并阻止点燃、改善岩浆中的移动与视野。
  - 风行药：提升移动速度和跳跃，并免疫摔落伤害。
  - 强化灵药：提高法术强度倍率、降低法术冷却倍率。
  - 灵视剂：夜视，并高亮附近的矿石、箱子、木桶和潜影盒。
- **研究进度**：依次为 `observation` → `crucible` → `distillation` → `transmutation` / `mixing`。前置未完成时设备不会打开；默认要求研究，可在 `archessential-alchemy.toml` 中关闭。进度可以在原版进度界面查看。
- **魔法研习手册**：使用 Patchouli，包含基础学与炼金学的双语条目，可在创造模式“元质工艺”分页获取，或按配方合成。

> 研究台目前是早期原型：放入研究物、纸、羽毛和墨囊，记住三个数字并按顺序点击，成功后获得研究笔记（右键 +1 级经验）。它与上面的炼金研究进度尚未打通，互动和模型仍在整改中。

## 截图

0.5.0 实机验收截图（2026-12-15，Minecraft 1.20.1 / Forge 47.4.28 / Java 17）：

| 炼金转化炉完成一次配方 | 密封元质蒸馏器装瓶输出 |
| --- | --- |
| ![炼金转化炉完成一次配方](docs/images/2026-12-15_18.39.33.png) | ![密封元质蒸馏器装瓶输出](docs/images/2026-12-15_18.52.49.png) |
| 炼金坩埚直接投料与装瓶 | 创造模式“元质工艺”物品页 |
| ![炼金坩埚直接投料与装瓶](docs/images/2026-12-15_18.49.07.png) | ![创造模式“元质工艺”物品页](docs/images/2026-12-15_18.43.56.png) |

## 安装

要求：

- Minecraft **1.20.1**
- Forge **47.4.28**（模组声明兼容 Forge 47+）
- Java **17**
- **Patchouli 1.20.1-85-FORGE**（必需；用于魔法研习手册）

目前没有发布正式 Release，请从源码构建，或使用 CI 上传的构建产物。构建产物是 `build/libs/archessential-0.5.1.jar`；把模组 JAR 和 Patchouli 一起放进 `mods/` 文件夹即可。

## 构建

需要 JDK 17；资源静态检查需要 Python 3（CI 使用 3.11）。

```bash
git clone https://github.com/Campfire-Dev-Team/Archessential-Craft.git
cd Archessential-Craft

# Linux / macOS
./gradlew --no-daemon build
./gradlew --no-daemon runGameTestServer
./gradlew genIntellijRuns

# Windows
gradlew.bat --no-daemon build
gradlew.bat --no-daemon runGameTestServer
gradlew.bat genIntellijRuns
```

Windows PowerShell 也可以使用仓库里的 `gradlew17.ps1`，它会检查并使用 JDK 17（`JAVA_HOME` 或本地 `.toolchains`）：

```powershell
python tools/validate_resources.py
.\gradlew17.ps1 build
.\gradlew17.ps1 runGameTestServer
```

`./gradlew --no-daemon build runGameTestServer` 会运行全部 39 项 Forge GameTest。本地 JDK、Gradle 缓存和运行目录不纳入 Git；客户端视觉测试使用 `run-visual/`，自动测试使用 `run-gametest/`。

## 开发

| 路径 | 内容 |
| --- | --- |
| `src/main/java/.../magic` | 玩家与区块魔力、物品元质数据、法术数值 |
| `src/main/java/.../alchemy` | 四台炼金设备、配方、药剂、药效和研究进度 |
| `src/main/java/.../client` | 炼金界面、魔力 HUD、视觉药效 |
| `src/main/resources/data` | 配方、物品元质、进度、世界生成、掉落表 |
| `src/main/resources/assets` | 模型、贴图、语言、Patchouli 手册 |
| `art_sources/` | Aseprite / Blockbench 源文件与导出素材 |
| `tools/` | 资源校验与已验收素材的导出脚本 |
| `docs/` | 设计、使用验收、版本说明与开发交接 |

首次接手先读 [开发交接](docs/开发交接.md) 和 [贡献流程](CONTRIBUTING.md)。目前有 39 项 Forge GameTest，放置在主源码中供 Forge 发现（仅在非生产环境注册测试夹具）；CI 依次执行资源校验、构建、GameTest，并上传 JAR 和同版本发布说明。每次修改 `gradle.properties` 的 `mod_version` 时，必须在 `docs/versions/` 添加同名说明（中文在前、英文在后），否则构建会失败；推送 `v<版本>` 标签会触发草稿 Release。

进一步阅读：

- [模组框架设计](docs/模组框架设计.md)、[炼金学与自动化设计](docs/炼金学与自动化设计.md)（长期方向，规划不等于已实现）
- [多方块框架](docs/多方块框架.md)（固定图案识别与生命周期层，含 tier 升级、可选模块、能力门禁、端口代理、结构所有权、错误分类、摘要同步与调试命令）与[多方块结构实现研究](docs/多方块结构实现研究.md)（设计依据）
- [多方块 API 扩展清单](docs/多方块API扩展清单.md)（P0–P2 主体已完成；剩余验证、预览与模块约束待办）
- [炼金学 0.5.0 使用与验收](docs/炼金学0.5.0使用与验收.md)（操作、自动化接口与配方格式）
- [首个测试版发布前整改清单](docs/首个测试版发布前整改清单.md)（剩余工作）
- [0.5.1 更新说明](docs/versions/0.5.1.md) 与 [0.5.0 实机验收记录](docs/0.5.0实机验收记录.md)
- [Forge 1.20.1 文档](https://docs.minecraftforge.net/en/1.20.1/)

## 现状与限制

- 0.5.x 仍在开发中，尚未发布正式版本；研究台交互与模型、魔力 HUD 美术、首次进入世界发放手册、新生成区块的秘银分布验收仍在整改清单中。
- 反应堆、现代魔力工厂、地脉和具体战斗法术尚未完整实现，设计文档中相关章节属于规划。
- 自动测试不能替代视觉和手动交互验收；涉及界面或材质的改动需要实际客户端检查。

## 许可

本项目代码采用 [MIT + NO CLAUDE License（MITNC-1.0）](LICENSE)，SPDX 标识为 `LicenseRef-MITNC-1.0`，构建出的 JAR 内包含许可文本。它在 MIT 式许可条款上增加了第 2 条对 Anthropic, PBC 及其关联方等 Excluded Party 的限制，不是 OSI 开源许可。第三方组件与素材遵循各自许可，详见 [美术来源](src/main/resources/ART_CREDITS.txt)；可编辑的美术源文件保留在 `art_sources/`。

---

## English

**Archessential Craft** is an alchemy and magic-research mod for Minecraft 1.20.1 (Forge). Inspect the essence of items, break materials down with alchemy machines, and combine the recovered elements and qualities into alloys, elixirs and other alchemical goods.

Current version: **0.5.1** — a development build with no public release yet. See the [0.5.1 release notes](docs/versions/0.5.1.md).

![Item and machine texture overview](art_sources/v050/asset_review.png)

### Features

- **Essence and mana.** Every item carries four elements (water, fire, earth, air) and three qualities (vital, flowing, stable), loaded from data packs. A Magic Lens reports held-item essence (exact numbers after Distillation research) and whether the current chunk has more, less or the same mana as the baseline. Player mana is shown in the top-left HUD; chunk mana is deterministic from world seed, dimension and chunk position and drives natural regeneration.
- **Alchemy machines.** The Alchemical Crucible has no GUI: right-click to feed one item, bottle up to 16 essence with a glass bottle, or check/recover contents empty-handed. The Essence Distiller separates essence into a chosen type using vanilla furnace fuels. The Transmutation Furnace crafts alchemy recipes from 12 ingredient slots, a catalyst slot and 8 output slots. The Potion Mixer blends 1–3 potions into splash or lingering potions or an alchemical cocktail without multiplying effects. Bottled essence takes ordinary ingredient slots; unused essence and empty bottles are returned.
- **Materials, elixirs and research.** Three alloys, mithril ore and a blast-furnace chain, seven elixirs (restoration, spellward, cleansing, salamander, windwalking, empowerment, spirit sight), and advancement-based research tiers. A Patchouli guide is included. A prototype research table exists but is not yet connected to the alchemy progression.
- **Automation.** Hoppers and pipes work through sided item handlers; comparators report progress; redstone signals pause machines (the crucible has no pause). See the usage document for per-machine interface details.

### Install and build

Requirements: Minecraft 1.20.1, Forge 47.4.28 (Forge 47+ declared), Java 17 and Patchouli 1.20.1-85-FORGE (required). No Release has been published yet; build from source or use a CI artifact:

```bash
git clone https://github.com/Campfire-Dev-Team/Archessential-Craft.git
cd Archessential-Craft
./gradlew --no-daemon build runGameTestServer
```

The JAR and release notes are written to `build/libs/`. Validation uses Python 3: `python tools/validate_resources.py`. See [development handover](docs/开发交接.md) and [CONTRIBUTING](CONTRIBUTING.md) for the project layout, PR workflow and the 39 GameTests.

### Status and license

Reactors, modern mana factories, ley lines and concrete combat spells are not implemented; the research table, mana HUD art and first-join guide are still being reworked. Automated tests do not replace in-game visual and interaction checks.

Project code is licensed under the [MIT + NO CLAUDE License (MITNC-1.0)](LICENSE), SPDX identifier `LicenseRef-MITNC-1.0`; the license text is included in the JAR. It adds a Section 2 exclusion for Anthropic, PBC and its affiliates and related Excluded Parties to MIT-style terms and is not an OSI open-source license. Third-party components and art sources keep their own licenses; see [ART_CREDITS.txt](src/main/resources/ART_CREDITS.txt).
