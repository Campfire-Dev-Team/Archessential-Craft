# Goety 精酿药水与原版 Potion 体系兼容性研究

- 研究日期：2026-12-20
- Goety 快照：`Polarice3/Goety-2` 的 `1.20` 分支，commit `2411ca32381e3daee6fc3a9d6934e453c12b1f7a`，`mod_version=2.5.61.1`，Minecraft 1.20.1 / Forge
- 本地对照：Archessential-Craft `main` `4b97837`
- 方法：只读 Goety 源码和本项目源码，没有安装 Goety 做运行测试。下文说“Goety 的行为”，均指这个快照。
- 后续实现：已采纳“标准效果进入混合药剂，不可转移效果返回残余 Goety 精酿”的拆分方案，见 [Goety 精酿拆分接入设计](Goety精酿拆分接入设计.md)。

## 结论

**标准药水效果那一层可以转译，整套精酿系统不能等价转译成原版 `Potion` 体系。**

更具体地说：

1. Goety 精酿中由 `MobEffect` 驱动的部分，已经使用原版格式的 `MobEffectInstance` 保存，可以交给 `PotionUtils`、原版 `PotionItem` 或本项目的药水处理代码读取。
2. Goety 真正特有的自建 `BrewEffect` 不是 `MobEffect`，不走 Forge 效果注册表，而是通过自己的 `BrewId` 保存和分派；其中不少是改造方块、区域效果、召唤生物等“世界动作”，原版 `Potion` 无法表达。
3. AOE、Lingering、Quaff、Velocity、Aquatic、FireProof 等精酿修正值，以及精酿的投掷物、药雾，也不是 `Potion` 数据的一部分。要把它们全部保留下来，需要保留 Goety 的物品类、实体和事件逻辑，或者另写一套对应实现。
4. **对 Archessential 的直接影响**：现在不要把 `goety:brew` 直接当作普通 `PotionItem` 塞进 `PotionMixing`/`ElixirFormulation`。前者会直接拒绝它，后者可能只加工标准效果、留下未同步处理的自建精酿 NBT，产生半转换结果。

一句话：**能做“把标准药水效果读出来”的适配，不能做“把所有精酿换成原版药水物品和原版酿造配方”的无损转译。**

## 1. Goety 精酿的数据结构

### 1.1 物品类型

Goety 精酿有四种物品：

| 物品 ID | 类 | 说明 |
|---|---|---|
| `goety:brew` | `BrewItem` | 饮用型精酿 |
| `goety:splash_brew` | `SplashBrewItem` | 投掷型 |
| `goety:lingering_brew` | `LingeringBrewItem` | 滞留型 |
| `goety:gas_brew` | `SplashBrewItem` 的另一个注册项 | 药雾型 |

它们都继承自 `BrewItem`，而 **`BrewItem` 继承的是普通 `Item`，不是原版 `PotionItem`**。这会直接影响本项目的输入类型检查。

`BrewItem` 的饮用流程是：

- 遍历 `PotionUtils.getMobEffects(stack)`：实例效果直接调用 `applyInstantenousEffect`，持续效果通过 `livingEntity.addEffect` 添加。
- 再遍历 `BrewUtils.getBrewEffects(stack)`：对每个自建 `BrewEffect` 调用 `drinkBlockEffect`。
- 饮用时间由 `32 - BrewUtils.getQuaff(stack)` 决定，不是原版药水固定的 32 tick。

来源：[BrewItem.java][gb-brewitem]、[BrewItem.java 的 use 时长][gb-brewitem-use]。

### 1.2 NBT：标准部分与精酿私有部分并存

Goety 在精酿物品上同时写了两类效果列表：

| NBT 键 | 类型 | 说明 |
|---|---|---|
| `CustomPotionEffects` | `ListTag<CompoundTag>` | 标准 `MobEffectInstance` 列表，序列化格式与原版一致 |
| `CustomBrewEffects` | `ListTag<CompoundTag>` | Goety 自建 `BrewEffectInstance` 列表 |
| `CustomPotionColor` | int | 原版也支持的自定义颜色 |
| `AreaOfEffect` | int | 范围等级 |
| `Lingering` | float | 滞留修正值 |
| `Quaff` | int | 缩短饮用时间 |
| `Velocity` | float | 投掷速度修正 |
| `Aquatic` / `FireProof` | boolean | 水下/火焰修正 |
| `CustomBrew` | boolean | Goety 自己写入的标记 |

`CustomBrewEffects` 里每个元素大致是：

```text
{
  BrewId: "effect.goety.<内部 id>",
  Amplifier: 0b,
  Duration: <整数>
}
```

`BrewId` 是 Goety 自行维护的字符串（默认形式为 `effect.goety.<id>`），不是 `MobEffect` 的 Forge 注册名；`Amplifier` 和 `Duration` 由 `BrewEffectInstance.save` 直接写入。

Goety 合成药酿时，会把两类效果分别收集到 `effects` 和 `blockEffects`，然后通过 `BrewUtils.setCustomEffects` 分别写进 `CustomPotionEffects` 和 `CustomBrewEffects`。精炼/增幅后的持续时间、等级等对两类列表各自计算。

来源：[BrewUtils.java 的效果读写][gb-brewutils-nbt]、[BrewEffectInstance.java 的保存与读取][gb-brewinstance]、[BrewCauldronBlockEntity.java 的 getBrew][gb-cauldron-brew]。

### 1.3 两类效果的本质区别

Goety 精酿的效果实际分两类：

1. **`MobEffect` 的包装**
   `PotionBrewEffect` 继承自 `BrewEffect`，但内部持有一个真正的 `MobEffect`，并把 `applyEffectTick`、`applyInstantenousEffect` 等调用转交给它。合成时，`BrewCauldronBlockEntity.getBrew` 会把它重新压成标准 `MobEffectInstance`，放进 `CustomPotionEffects`。
   原版效果（例如速度、抗火、再生）和 Goety 自己注册的 `MobEffect`（例如 `climbing`、`spasms`）都走这一条路。Goety 自己的 `BrewingRecipe` 的 `output` 也是 `MobEffect`，因此其他模组的 `MobEffect` 也能通过数据配方加入精酿。

2. **真正的自建 `BrewEffect`**
   自建类直接继承 `BrewEffect`，例如作物收获、爆炸、淹水、冻结、召唤亡灵、净化、吸血、传送等。它们没有注册成 `MobEffect`，而是通过 Goety 内部的 `Map<String, BrewEffect>` 按 `BrewId` 查找。
   `BrewEffect` 提供的回调包括 `applyBlockEffect`、`applyDirectionalBlockEffect`、`applyInstantenousEffect`、`drinkBlockEffect` 等；其中许多需要 `Level`、`BlockPos`、朝向、区域半径等上下文。

`BrewEffects` 的注册同时包含这两种类型：标准包装项（`new PotionBrewEffect(...)`）和自建项（例如 `HarvestBlockEffect`、`RaiseDeadBrewEffect`）。

来源：[PotionBrewEffect.java][gb-potionbreweffect]、[BrewCauldronBlockEntity.java 的 getBrew][gb-cauldron-brew]、[BrewEffect.java][gb-breweffect]、[BrewEffects.java][gb-breweffects]、[BrewingRecipe.java][gb-brewingrecipe]。

### 1.4 使用和投掷都不只依赖 NBT

`BrewItem` 不是 `PotionItem`，其子类又实现了精酿专用的投掷和药雾逻辑。`BrewUtils` 还会：

- 根据 `AreaOfEffect` 扩大作用范围；
- 按 `BrewEffect.canLinger()` 决定自建效果是否进入滞留云；
- 用 `Quaff` 改变饮用时长、用 `Velocity` 改变投掷速度；
- 用 `Aquatic`、`FireProof` 等修正精酿的表现；
- 对标准效果和自建效果分别应用，自建效果还可能在命中方块或实体时执行。

这些行为依赖 Goety 自己的物品类、投掷物实体、效果云实体和 `BrewUtils`，并不由 `Potion` 决定。

来源：[BrewUtils.java 的命中与效果应用][gb-brewutils-hit]、[BrewUtils.java 的滞留/药雾][gb-brewutils-cloud]。

### 1.5 Goety 自己也没有把所有精酿放进 Potion 注册表

Goety 的 `Potion` 注册项只有 4 个：`climbing`、`long_climbing`、`spasms`、`long_spasms`。绝大多数精酿的效果数据是在物品 NBT 里动态生成的，不是每一种组合都注册一个 `Potion`。

这个事实很关键：**Goety 自己采用的就是“标准效果用原版格式，精酿扩展留在自定义 NBT/逻辑里”的混合模型**，而不是完整的原版 Potion 模型。

来源：[ModPotions.java][gb-modpotions]。

## 2. 原版 Potion 体系能承载什么

在原版 1.20.1 中，相关能力大致是：

- `Potion`：注册期定义，内部是一个固定的 `List<MobEffectInstance>`；可以有多个效果，但通常用于固定组合。
- `PotionItem`：固定饮用时长/动画；饮用时把 `PotionUtils.getMobEffects` 的结果应用到饮用者。
- `PotionUtils.getMobEffects`：把 `"Potion"` 注册项中的效果和 `CustomPotionEffects` 中的自定义效果合并。
- `CustomPotionEffects`：可以在现有药水物品上追加动态的标准效果。
- `CustomPotionColor`：原版会读取它作为颜色。
- 原版喷溅药水、滞留药水是单独的物品类和实体行为，不是 `Potion` 对象里的几个布尔字段。

因此，原版体系能承载的是 **“效果类型 + 持续时间 + 等级 + 显示标记”** 的组合；它不能保存“范围多少”“喝了多快”“命中方块后爆破/收割/淹水/召唤”这类行为。即使把 Goety 自建效果强行包装成某个 `MobEffect`，也会失去方块位置、朝向和投掷命中上下文。

另外：

- 如果把每个动态组合都注册成 `Potion`，组合数会受催化剂、等级、持续时间、AOE、祭品等维度影响，不适合作为数据转译方案。
- 固定组合仍然可以注册 `Potion` 或写成 `CustomPotionEffects`；它们只是标准效果数据，不能顺带带走 Goety 的私有精酿数据。

## 3. 可转译矩阵

| Goety 内容 | 原版等价物 | 判断 |
|---|---|---|
| `CustomPotionEffects` 中的 `MobEffectInstance` | `Potion` / `CustomPotionEffects` | **可以原样转译**，保留效果、等级、剩余时长和隐藏标记 |
| `PotionBrewEffect` 包装的 `MobEffect` | 已变成 `MobEffectInstance` | **可以转译**；建酿时 Goety 本身就是这么存的 |
| Goety 注册的 `MobEffect`（如 `goety:climbing`） | Forge `MobEffect` | **有 Goety 时可以用原版药水数据读取**；脱离 Goety 则需要重写该效果类 |
| `CustomPotionColor` | `CustomPotionColor` | **可以原样保留** |
| `CustomBrewEffects` 列表 | 无 | **不能**；其中 `BrewId` 不是 `MobEffect` 注册名 |
| 自建 `BrewEffect` 的方块/区域/召唤行为 | 无 | **不能只靠 `Potion`**；需要自定义效果类、物品类、实体或事件处理 |
| AOE、Lingering、Quaff、Velocity、Aquatic、FireProof | 无 | **不能**；必须保留为自定义物品 NBT 并由自定义物品/事件消费 |
| `goety:brew` / `splash_brew` / `lingering_brew` | `potion` / `splash_potion` / `lingering_potion` | **部分可以**；物品类型可映射，但精酿附加字段会丢，`gas_brew` 没有直接对应物 |
| Goety 女巫坩埚的配方、灵魂成本、祭品、容量、修正材料 | 原版酿造台/原版投料规则 | **不能**；这是另一套配方与制作系统，不是 `Potion` 数据 |
| 原版药水的固定饮用时长 | `PotionItem` 固定 32 tick | **Quaff 无法保留**；需要自定义物品类 |

## 4. 三种“转译”路线

### 4.1 只转译标准药水数据（最可行）

适合场景：只需要把 Goety 精酿当作一个“带标准效果的药水”使用，不要求保留 Goety 的自建精酿效果和精酿修正值。

流程：

1. 用物品注册 ID 识别 `goety:brew` 等精酿物品。
2. 检查 `CustomBrewEffects` 是否为空。**如果有自建效果，不要直接转译**，否则会静默丢失。
3. 通过 `PotionUtils.getMobEffects(stack)` 读取标准效果（它会同时合并 `Potion` 和 `CustomPotionEffects`）。
4. 如果目标是原版药水物品，可以新建 `Items.POTION`（或按原物品映射成喷溅/滞留物品），设置 `Potions.WATER`、`CustomPotionEffects` 和 `CustomPotionColor`；效果本身的 `MobEffectInstance` 可以直接复制。
5. 如果目标只是本项目的药水混合器，则不需要先注册 `Potion`；继续沿用本项目的 `CustomPotionEffects` 路线即可。

伪代码（只表示数据关系，未在本项目中实现）：

```java
List<MobEffectInstance> standard = PotionUtils.getMobEffects(brewStack);
if (!hasCustomBrewEffects(brewStack)) {
    ItemStack out = new ItemStack(Items.POTION);
    PotionUtils.setPotion(out, Potions.WATER);
    PotionUtils.setCustomEffects(out, standard);
    // 复制 CustomPotionColor；不要复制 CustomBrewEffects 和精酿修正值
}
```

限制：

- 丢弃 `CustomBrewEffects`、AOE、Lingering、Quaff、Velocity、Aquatic、FireProof 等；
- 不还原 Goety 的投掷物、药雾、自建效果；
- 仍然依赖效果所引用的 `MobEffect` 注册项。由 Goety 注册的效果只有在 Goety 存在时才能解析；
- 原版 `Potion` 不需要为每个动态组合新增注册项，使用 `CustomPotionEffects` 即可。

### 4.2 给 Archessential 加只读兼容适配器（推荐）

如果目标是把 Goety 精酿接入本项目的混合/精炼机器，建议做一个独立的可选兼容层，而不是让现有药水代码无条件接受 `BrewItem`：

1. 用物品注册 ID 识别精酿，不把 Goety 作为必需依赖。
2. **没有 `CustomBrewEffects`**：可以把它的标准效果作为普通药水输入，按本项目现有的 `PotionMixing`/`ElixirFormulation` 逻辑处理；如果需要输出原版药水物品，再做 4.1 的映射。
3. **有 `CustomBrewEffects`**：默认拒绝并给出明确提示，而不是丢掉自建效果后继续运行；若确实需要这些效果，再为白名单内的效果写独立适配器。
4. 仅对“饮用者自身立即生效”、且语义确实能对应为 `MobEffect` 的自建效果考虑转换；需要方块坐标、朝向、范围、召唤或投掷上下文的效果不要硬塞进 `MobEffect`。
5. 保留原始 `CustomBrewEffects` 的检测，而不是只看 `PotionUtils.getMobEffects` 是否为空；后者完全看不到自建列表。

这条路线能把“标准效果”与“Goety 私有精酿行为”分开，不会出现半转换；代价是不能支持全部 Goety 精酿。

### 4.3 全量语义移植（不是原版 Potion 转译）

要保留所有精酿效果，需要同时移植：

- 每个自建 `BrewEffect` 的 Java 行为；
- `BrewItem`、投掷物、`BrewEffectCloud`、`BrewGas` 等实体/物品逻辑；
- AOE、Lingering、Quaff、Velocity、Aquatic、FireProof 等修正字段的处理；
- 女巫坩埚的配方、成本、祭祀与容量逻辑。

这相当于移植 Goety 的整套 brewing 子系统，而不是“把精酿 NBT 翻译成 `Potion`”。其中方块类效果尤其无法只依靠 `MobEffectInstance` 完成。

## 5. 对 Archessential 当前代码的影响

### 5.1 `PotionMixing` 会直接拒绝 Goety 精酿

[PotionMixing.java](../src/main/java/io/github/SanWhite0/archessential/alchemy/PotionMixing.java#L23) 当前要求输入物品是 `PotionItem`：

```java
if (!(stack.getItem() instanceof PotionItem)) return null;
```

`BrewItem` 不是 `PotionItem`，所以即使一个精酿只包含标准 `MobEffectInstance`，它也会被直接拒绝。要兼容需要显式的物品类型/注册 ID 判断，不能只依赖 `PotionItem`。

### 5.2 `ElixirFormulation` 可能只改标准效果，留下未同步的自建数据

[ElixirFormulation.java](../src/main/java/io/github/SanWhite0/archessential/alchemy/ElixirFormulation.java#L14-L23) 的流程是：

- 通过 `PotionUtils.getMobEffects` 只读到标准效果；
- `original.copy()` 会带来原本的所有 NBT；
- 随后只重写 `Potion` 和 `CustomPotionEffects`。

如果意外把一瓶 Goety 精酿传进去，标准效果的时长/等级会被处理，但 `CustomBrewEffects` 和 AOE 等字段仍原样保留，结果是一瓶“标准部分被改过、精酿部分没被改过”的精酿；它不是完整转换，也不是原样保留。因此兼容层必须在进入精炼前就按 `CustomBrewEffects` 做判定。

### 5.3 本项目自身的药水数据模型已经适合标准部分

[AlchemyEffects.java](../src/main/java/io/github/SanWhite0/archessential/alchemy/AlchemyEffects.java#L28-L39) 和 [PotionMixing.java](../src/main/java/io/github/SanWhite0/archessential/alchemy/PotionMixing.java#L34-L40) 都在使用：

- 固定的 `Potion` 注册项，和
- 动态 `CustomPotionEffects` + `CustomPotionColor`。

这和 Goety 标准效果层的存储方式一致。因此，**标准部分的读取不存在格式障碍，真正的障碍是 Goety 精酿物品类、私有效果列表和精酿修正值**。

## 6. 建议

如果后续要做兼容，建议按这个顺序：

1. 先只实现“只读识别 + 有自建精酿效果就拒绝”的适配；不要静默转译。
2. 再考虑把无 `CustomBrewEffects` 的 Goety 精酿接入混魔/精炼流程。
3. 最后按需求挑少量纯实体效果写白名单；不要试图把所有自建 `BrewEffect` 塞进 `MobEffect`。
4. 原版酿造台配方不建议自动生成：Goety 的坩埚、灵魂成本、祭品、容量和修正材料不是原版 `BrewingRecipeRegistry` 能表达的；固定单效果药水可以手工注册，但不等于转译整套精酿。

## 7. 研究限制与后续验证

- 本文结论基于 Goety `1.20` 分支的源码快照，未在不同 Goety 版本上复测。
- 未安装 Goety 做运行测试；需要用 Goety 2.5.61.1 实际生成一瓶标准精酿、一瓶自建效果精酿，确认其 NBT 和物品注册 ID 后再写适配代码。
- 本结论针对 Minecraft 1.20.1。1.20.5 之后物品数据迁移到 Data Components，相关表示方式会变，但“不能由 `Potion` 承载方块/世界行为”的边界仍然存在。
- Goety 源码为 MIT 许可；即使许可允许，直接复制整套自建效果代码仍会带来维护和依赖耦合，优先使用兼容层或重写所需的最小行为。

## 参考

### Goety 源码（commit `2411ca3`）

[gb-brewitem]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/items/brew/BrewItem.java#L35-L122
[gb-brewitem-use]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/items/brew/BrewItem.java#L111-L121
[gb-brewutils-nbt]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/utils/BrewUtils.java#L53-L232
[gb-brewutils-hit]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/utils/BrewUtils.java#L394-L460
[gb-brewutils-cloud]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/utils/BrewUtils.java#L541-L590
[gb-brewinstance]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/effects/brew/BrewEffectInstance.java#L127-L149
[gb-cauldron-brew]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/blocks/entities/BrewCauldronBlockEntity.java#L756-L844
[gb-potionbreweffect]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/effects/brew/PotionBrewEffect.java#L9-L50
[gb-breweffect]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/effects/brew/BrewEffect.java#L18-L119
[gb-breweffects]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/effects/brew/BrewEffects.java#L69-L184
[gb-brewingrecipe]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/crafting/BrewingRecipe.java#L22-L138
[gb-modpotions]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/items/ModPotions.java#L20-L24
[gb-moditems]: https://github.com/Polarice3/Goety-2/blob/2411ca32381e3daee6fc3a9d6934e453c12b1f7a/src/main/java/com/Polarice3/Goety/common/items/ModItems.java#L169-L172

- [BrewItem.java][gb-brewitem]：精酿的饮用入口和效果应用
- [BrewUtils.java][gb-brewutils-nbt]：两类 NBT 效果、修正值、颜色和命中处理
- [BrewEffect.java][gb-breweffect]：自建精酿效果基类
- [BrewEffectInstance.java][gb-brewinstance]：`BrewId`/`Amplifier`/`Duration` 的持久化
- [BrewCauldronBlockEntity.java][gb-cauldron-brew]：坩埚如何把标准 `MobEffect` 和自建 `BrewEffect` 分开收集
- [PotionBrewEffect.java][gb-potionbreweffect]：`MobEffect` 包装层
- [BrewingRecipe.java][gb-brewingrecipe]：精酿配方输出 `MobEffect`，并带灵魂成本、容量、祭品字段
- [ModPotions.java][gb-modpotions]：Goety 只注册了 4 个固定 `Potion`
- [ModItems.java][gb-moditems]：四种精酿物品的注册名
- [Goety Wiki: Brewing](https://goety.wiki.gg/wiki/Brewing)：Goety 药酿机制的玩家端说明

### 本项目源码

- [PotionMixing.java](../src/main/java/io/github/SanWhite0/archessential/alchemy/PotionMixing.java)
- [ElixirFormulation.java](../src/main/java/io/github/SanWhite0/archessential/alchemy/ElixirFormulation.java)
- [AlchemyEffects.java](../src/main/java/io/github/SanWhite0/archessential/alchemy/AlchemyEffects.java)
