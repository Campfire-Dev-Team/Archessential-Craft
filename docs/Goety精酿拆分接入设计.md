# Goety 精酿拆分接入设计

- 状态：已实现（`goetyBrewSplit` GameTest 覆盖拆分逻辑）
- 日期：2026-12-20
- 前置研究：[Goety 精酿药水与原版 Potion 体系兼容性研究](Goety精酿药水与原版Potion体系兼容性研究.md)

## 1. 目标

把一瓶 Goety 精酿拆成两个输出：

1. **可转移层**：标准 `MobEffectInstance`（Goety 写在 `CustomPotionEffects` 里的效果）进入我们的混合药剂，按现有 `PotionMixing` 规则合并。
2. **不可转移层**：Goety 的 `CustomBrewEffects`（自建 `BrewEffect`）和精酿修正值，留在同物品类型的残余 Goety 精酿中返回。

这样既不把不可转移效果塞进原版 `Potion`，也不因为一瓶精酿含私有数据就丢掉它的标准效果。

## 2. 输入识别

不引入 Goety 的 Java 依赖；按注册 ID 识别以下四种物品（Goety 2.5.61.1 / Minecraft 1.20.1 快照）：

- `goety:brew`
- `goety:splash_brew`
- `goety:lingering_brew`
- `goety:gas_brew`

`GoetyBrewCompat.isBrew(ItemStack)` 用 `ForgeRegistries.ITEMS.getKey` 查上述 ID。Goety 没安装时，这些物品自然不存在，不影响现有药水流程。

## 3. NBT 拆分规则

### 3.1 可转移层

通过 `PotionUtils.getMobEffects(stack)` 读取。它包含：

- `Potion` 标签指向的固定药水效果；
- `CustomPotionEffects` 列表中的标准 `MobEffectInstance`。

这一层的效果进入 `PotionMixing` 现有的合并逻辑：

- 同种效果取更长持续时间和更高等级；
- 不同效果相加；
- 总效果数上限仍为 8；
- 药水输入份数上限仍为 3，Goety 精酿也占一份。

### 3.2 残余 Goety 精酿

只有 `CustomBrewEffects` 列表非空时，才为这瓶输入生成一瓶残余精酿：

```text
residual = stack.copyWithCount(1)
residual.tag.remove("Potion")
residual.tag.remove("CustomPotionEffects")
residual.tag.remove("CustomPotionColor")
```

保留：

- `CustomBrewEffects`（其中每个 `BrewId`、`Amplifier`、`Duration` 不动）；
- `CustomBrew` 标记；
- `AreaOfEffect`、`Lingering`、`Quaff`、`Velocity`、`Aquatic`、`FireProof` 等修正值；
- 原物品类型（`goety:brew` 的残余仍是 `goety:brew`，喷溅/滞留/药雾同理）。

不保留：

- `Potion` 标签：残余必须是“只有自建精酿效果”的 Brew。不能留成 Water，否则 Goety 的投掷命中逻辑可能把它当水瓶处理；
- `CustomPotionEffects`：标准效果已经转走；
- `CustomPotionColor`：让 Goety 按残余的自建效果重新算颜色。

### 3.3 什么时候不生成残余

- `CustomBrewEffects` 缺失或为空：只做标准混合，不生成残余 Brew。
- 所有输入都没有标准效果：`PotionMixing.mix` 返回失败，不产出空药水，也不消耗物品。

只有 `CustomBrewEffects`、没有标准效果的 Brew 可以和别的标准药水一起投入：标准药水提供混合药剂的效果，Brew 返回残余。单个没有标准效果的 Brew 不能单独产生混合药剂。

### 3.4 修正值的归属

修正值和原物品类型只保留在残余 Brew 上：

- 标准药水输出不继承 AOE、Lingering、Quaff、Velocity、Aquatic、FireProof；
- 标准药水输出仍由我们现有的火药、龙息、空白瓶规则决定是复方炼金药剂、喷溅药水还是滞留药水；
- 如果原瓶没有 `CustomBrewEffects`，就不会生成残余 Brew，因此它上面的非标准修正值不会被转移或保留。

这是有损拆分，不是把整套 Goety brewing 系统搬进我们的机器。

## 4. 混合机器与瓶子结算

`MixerBehavior` 的产物列表变为：

1. 标准混合药剂；
2. 每个带 `CustomBrewEffects` 的 Goety 精酿对应的残余 Brew；
3. 需要返还的空玻璃瓶。

空玻璃瓶规则：

| 输入 | 空瓶返还 |
|---|---|
| 普通 `PotionItem` / 我们的药剂 | 返还一个空玻璃瓶（保持现状） |
| Goety 精酿，无 `CustomBrewEffects` | 返还一个空玻璃瓶（同普通药水） |
| Goety 精酿，有 `CustomBrewEffects` | 不额外返还空瓶；它的瓶子已经成为残余 Brew |
| 生成混合药剂本身 | 仍需要一个输入里的空玻璃瓶，沿用现有 `emptySlot` 规则 |

`PotionMixing.Mix` 增加残余 Brew 列表，`MixerBehavior` 把它们加入 `MachineJob.results`；输出容量不够时整次操作失败，不消耗输入。现有 `MachineOutput` 已支持多件产物。

## 5. 代码落点

- 新增 `GoetyBrewCompat.java`：物品 ID 识别、`CustomBrewEffects` 检测、残余 Brew 构造。只使用原版 NBT/Potion API，不引用 Goety 类。
- `PotionMixing.java`：
  - `Mix` 增加 `List<ItemStack> residuals`；
  - 输入循环识别 Goety 精酿；
  - 标准效果照常合并；
  - 有 `CustomBrewEffects` 时保存残余 Brew；
  - 全部标准效果为空时返回失败。
  - `emptyBottleCount` 计算普通药水和标准-only Goety 精酿应返还的空瓶数；机器与测试共用这份规则。
  - 效果合并保留显示标记；任一侧是无限时长时结果仍为无限时长。
  - 保留一个包内可注入识别器的 `mix(List<ItemStack>, Predicate<ItemStack>)` 重载，让 GameTest 不依赖真实 Goety 物品。
- `MixerBehavior.java`：
  - 把 `mix.residuals()` 加入结果；
  - 计算空瓶时，Goety 精酿按“有无 `CustomBrewEffects`”区分。

## 6. GameTest 计划

新增一个 GameTest：`goetyBrewSplit`。

用普通物品加 Goety 格式 NBT 作为测试替身，通过包内识别器重载验证：

- 标准效果能进入混合药剂，原有合并规则不变；
- 有标准效果 + `CustomBrewEffects` 时，同时得到混合药剂和残余 Brew；
- 残余 Brew 保留原物品、原类型、`BrewId`/等级/持续时间、AOE 等修正值；
- 残余 Brew 已移除 `Potion`、`CustomPotionEffects`、`CustomPotionColor`；
- 只有 `CustomBrewEffects` 的 Brew 可以和普通药水一起混合并返回残余 Brew；
- 所有输入都没有标准效果时，`mix` 返回 null；
- 原始输入物品的 NBT 不被原地修改。
- 多瓶带自建效果的精酿会分别返回残余 Brew；普通药水与标准-only 精酿的空瓶返还数量正确；
- 无限时长与有限时长的同种效果合并后仍保持无限时长。

GameTest 不安装 Goety，也不断言 Goety 自己如何执行残余 Brew 的自建效果；那部分由 Goety 的 `BrewItem` / `BrewUtils` 负责，真实联调需要另装 Goety。

## 7. 明确不做

- 不在本项目里重写 41 个 Goety `BrewEffect`。
- 不把 Goety 的坩埚配方、祭品、灵魂成本、容量搬进炼丹机器。
- 不把残余 Brew 再转成普通 `PotionItem`。
- 不修改 `ElixirFormulation`；精炼仍只服务我们的 `ElixirItem` 输出。
