# 多方块 API 扩展清单

> 日期：2026-12-28（P0、P1 完成后更新）
> 现状基线：[多方块框架](多方块框架.md)（固定图案层 + P0 匹配/tier/模块 + P1 门禁/I/O/端口/所有权）。
> 设计依据：[多方块结构实现研究](多方块结构实现研究.md)。

## 一句话结论

`multiblock` 包现在有 P0 的富匹配结果、可插拔 matcher、tier 家族升级、固定位置可选模块基础，以及 P1 的能力门禁、物品 I/O 视图、原子输出事务、端口代理和结构所有权。还没做的是模块数量/互斥/重复阵列、每 tier 朝向白名单、更专用端口变体和 P2 的性能/同步/可观测性；下面保留完整清单。

## P0：先升级结构定义与匹配结果

> 2026-12-28：P0 主体已完成并通过 GameTest；下面未勾选项是 P0 里明确留到后续的部分，不要当成已有功能。

- [x] **引入 `MultiblockMatch` 结果对象**：[已实现](多方块框架.md#匹配结果) `status`、`definition`、`anchor`、`rotation`、`tier`、`parts`、`mismatches`、`matchedModules`；旧 `MultiblockValidation` / `MultiblockValidator` 作为兼容视图保留。逐格“角色”标签与结构化错误分类仍在 P2。
- [x] **把 validator 抽象成策略接口**：`MultiblockMatcher` + `FixedPatternMatcher`；通过 `new MultiblockDefinition(id, pattern, matcher)` 注入自定义策略，控制器只调用 `definition.matcher()`。自定义策略仍以 Pattern 的包围盒做脏区与区块加载判断。
- [x] **多图案/多候选解析（第一版）**：`MultiblockFamily#resolve` 按 tier 从高到低尝试，首个 `FORMED` 胜出；遇到 `NOT_LOADED` 立即返回待加载；全部 `INVALID` 时取 mismatch 最少者（平手保留高 tier）。非 tier 的通用优先级/并列候选未做。
- [x] **升级体系**：`MultiblockFamily` + `TierDefinition`；替换主要结构方块后自动选出最高有效 tier，低 tier 作为降级回退。
- [x] **升级/降级的状态迁移规则**：第一版规定**控制器唯一、只换结构件**；升级/降级保持同一个控制器 BlockEntity，库存/进度/能量原地不动，不触发 `onStructureStateChanged`。换掉控制器方块的迁移与掉落不在本版内。
- [x] **tier 进入控制器生命周期**：`currentTier()`、`lastMatch()`、`onTierChanged(previousTier, currentTier, match)`；只在 FORMED→FORMED 且 tier 变化时调用，不会先拆后建。
- [x] **可选模块/附加结构（基础版）**：`MultiblockModule` + `MultiblockPattern.Builder#optional(moduleId, token, present[, absent])`；固定位置的一组格子整组存在或整组缺席（默认缺席为空气）；结果带 `matchedModules`，控制器新增 `onMatchedModulesChanged`，GameTest 覆盖出现/消失。
- [ ] **模块约束与重复**：min/max 数量、模块互斥、同类模块可重复阵列、可附带子图案或偏移拼接、条件性模块。
- [x] **区分可选语义**：`BlockPredicate.any()` 仍是“这一格必须存在但任意方块”；可缺席只能用 `optional` 声明，支持自定义 `present`/`absent` 谓词。数量上下限（“最多 N 个 / 至少 2 个”）仍属上一项未完成部分。
- [ ] **更灵活的朝向**：每档 tier 自己的允许旋转集合、镜像开关（当前是四向全开、无镜像）。

## P1：控制器的运行与 I/O

- [x] **通用能力路由/门禁 helper**：`MultiblockCapabilityGate` 随控制器内置；provider 可注册为任意面通配或精确某面，只在 `FORMED` 解析；状态变化、`invalidateCaps/reviveCaps` 时统一失效，`invalidateCapabilities()` 可在 tier/模块回调里按需失效。GameTest 覆盖通配/按面、失效与重建。
- [x] **tier/模块进入能力计算（数据与生命周期部分）**：框架把 `currentTier()`、`lastMatch().matchedModules()` 作为一等数据交给控制器，机器据此计算容量/槽数/可用配方；不提供跨机器的通用公式。测试验证 tier 升级、降级、失效再成形时同一个控制器/能力视图/库存保持不变。真实多方块机器接入时再写各自的容量和配方规则。
- [x] **端口/仓室代理（基础版）**：`MultiblockPortBlock` / `MultiblockPortBlockEntity` 只保存 `ControllerPos`，按 `MultiblockPortKind`（`ITEM`/`FLUID`/`ENERGY`/`MANA`）代理控制器能力；控制器自动绑定匹配 `parts` 中的端口，移除/解绑/失效/失能时让端口已发出的 `LazyOptional` 失效。输入/输出不同视图由控制器 `providePortCapability` 配合 `MultiblockItemIo` 决定。`ITEM` 端口有端到端 GameTest；其余类型和专用总线方块见下方未勾项。
- [ ] **更多端口变体与验证**：`FLUID`/`ENERGY`/`MANA` 端口的端到端测试；内置的“物品输入总线/输出总线”专用方块类型（当前由机器在 `providePortCapability` 中选视图）。
- [x] **外部 I/O 包装器**：`MultiblockItemIo` 用 `INPUT`/`OUTPUT`/`BOTH` 角色限制插入/抽取，`BOTH` 用于容器交换槽（物品合法性仍由内部 handler 决定）；`locked` 谓词在 job 预留期间同时锁住插入、抽取与 `isItemValid`；角色数必须等于内部槽数。能力门禁明确 `side == null` 走通配注册，按面注册不会泄漏。GameTest 覆盖所有角色和预留锁。
- [x] **事务与溢出策略**：`MultiblockTransfers` 提供整批物品规划/提交（按槽位上限与 `isItemValid` 累计，放不下不写）和整份流体模拟/填充（容量不足不提交），可先 `can...` 再提交；测试覆盖输出满不写入、刚好放得下才提交、跨槽累计；tier 升降与失效重成形不复制库存。框架不自动掉落：机器应在控制器方块真正被移除时掉一次自己的库存，不要在 UNFORMED/PENDING 掉落。
- [ ] **机器拆解掉落实测**：真实多方块机器接入后，验证破坏控制器只掉落一次、升级与拆解都不复制/丢失库存（测试夹具只验证了升级/失效重成形保持库存）。
- [x] **重叠/多控制器所有权**：`MultiblockClaims` 运行时按 `ServerLevel` 认领控制器的锚点 + 匹配 parts；先成形者拥有，后来者匹配结果转为 `INVALID` 并在 `claimConflicts()` 中报告坐标/拥有者，进入 UNFORMED 后按常规重试；拥有者失效/卸载/移除时释放。升级/降级由同一控制器原子替换认领，不换拥有者。已加 1×3 重叠结构 GameTest 覆盖拒绝、冲突坐标和释放后重新成形；认领表不持久化，重载后重新认领。

## P2：生命周期性能、同步与可观测性

- [ ] **结构化错误**：缺失格、多余格、模块冲突、tier 不足分类输出；保留坐标/期望/实际，并补充错误类型。
- [ ] **批量变更预算**：大爆炸或一次性建造时限制每 tick 最大校验数，或使用延迟队列防卡顿；当前只有 dirty + 合并，还没有预算/节流。
- [ ] **状态型部件变化过滤**：现在包围盒内任何 blockstate 变化都会标 dirty（控制器自己除外）；可改为检查该位置匹配结果是否真的变化。
- [ ] **完整区块/存档验证测试**：跨区块卸载→PENDING→加载重验、服务器重启、升级期间区块卸载、维度卸载清理。
- [ ] **客户端同步**：只同步 formed/tier/modules/摘要一次；客户端不跑 validator；可加 `getUpdatePacket`、BE 渲染边界。
- [ ] **预览/自动建造/调试**：复用同一个 PatternDefinition 做 ghost 预览、错误高亮、`/multiblock validate` 调试命令、Jade 显示缺失模块。
- [ ] **数据驱动注册**：代码注册仍是主路径；以后可加 datapack JSON、热重载、重复/遗漏 key 校验。现在明确不做。
- [ ] **API 整理和去测试污染**：把内部测试夹具从生产注册路径隔离或移出；补全 validator/registry 扩展点、版本兼容和 Javadoc。

## 现在已有什么（不需要重做）

- 固定 ASCII 图案 `MultiblockPattern`，最大 125 格，四向水平旋转，默认锚点 `C`。
- `BlockPredicate`：`block`、`tag`、`anyOf`、`air`、`any` 和自定义谓词。
- 代码注册：`MultiblockRegistry.register(new MultiblockDefinition(id, pattern))`，以及 `register(MultiblockFamily)`。
- 富匹配结果 `MultiblockMatch`：`FORMED / INVALID / NOT_LOADED`、tier、全部 parts、mismatch 坐标/期望/实际、`matchedModules`、`claimConflicts`；`MultiblockValidator` / `MultiblockValidation` 保留为兼容入口和视图。
- 可插拔 `MultiblockMatcher`，固定图案实现为 `FixedPatternMatcher`。
- tier 家族：`MultiblockFamily` / `TierDefinition` 从高到低解析、`currentTier()`、`onTierChanged`；升级只换结构件并保持控制器实例。
- 固定位置可选模块：`pattern.optional(...)` 整组存在或整组缺席，带 `matchedModules` 与 `onMatchedModulesChanged`。
- `MultiblockControllerBlockEntity`：事件驱动 dirty、下一 tick 合并校验、未成形每 20 tick 重试、区块 `PENDING`、读档重验、状态/tier/模块回调。
- `MultiblockControllerTracker` + `MultiblockEvents`：放置/破坏/邻居通知/爆炸只标记包围盒覆盖到的控制器。
- 能力门禁 `MultiblockCapabilityGate`、物品视图 `MultiblockItemIo`、原子输出事务 `MultiblockTransfers`。
- 端口代理：`MultiblockPortKind`、`MultiblockPortBlock`、`MultiblockPortBlockEntity`，控制器自动绑定/解绑端口。
- 结构所有权：`MultiblockClaims`（运行时）与 `MultiblockMatch.ClaimConflict`；控制器成形时认领、失效/移除时释放。
- 测试夹具演示能力门禁、tier 库存保持、物品端口代理和重叠结构所有权。
- 11 项 `MultiblockGameTests`（项目共 36 项）：四向坐标、自定义 matcher、成形/失效/能力门禁/合批校验、朝向重验、tier 升降与失效恢复库存保持、可选模块语义与回调、能力门禁通配/按面/失效、物品 I/O 角色与预留、原子传输、ITEM 端口代理、重叠所有权。

## 范围限制（当前明确没有）

- 没有镜像、动态尺寸、NBT 模板、JSON/数据包定义；自定义 matcher 目前仍受固定 Pattern 包围盒限制。
- 没有换控制器方块时的状态迁移/掉落事务；升级只换结构件。
- 可选模块只支持固定位置整组全有或全无；没有 min/max 数量、互斥、重复模块阵列、子图案或偏移拼接。
- 没有每 tier 的旋转/镜像白名单；也没有脱离 tier 家族的通用多候选优先级。
- 没有内置的输入/输出端口方块变体、自动推拉定时器或容器内容物返还策略；端口只按 `providePortCapability` 代理控制器视图，`FLUID`/`ENERGY`/`MANA` 端口只有类型常量，未做端到端测试。
- 结构认领只在运行时存在，不持久化，也没有调试命令查看；冲突时不会回退尝试更低 tier，且暂不处理认领 owner 在区块卸载/重载边界上的竞争（由重新校验接管）。
- 没有真实多方块机器的容量/配方公式 helper；`currentTier()`/`matchedModules` 已可供机器使用。
- 没有自动加载区块、客户端预览/同步。

## 建议的下一步

P0、P1 主体已完成（见上）；接下来按 P2 推进：

1. **结构化错误**：把 `claimConflicts`、模块缺失/部分存在、tier 不足、缺失格统一成分类错误。
2. **批量预算与状态型过滤**：限制每 tick 校验数量，比较该位置匹配结果而不是任何 blockstate 变化都标 dirty。
3. **区块/存档测试、客户端同步、调试/预览与 API 整理**。

P1 留下的未勾项（更多端口类型实测、机器拆解掉落实测、内置总线变体）和 P0 余项（模块数量/互斥/重复阵列、每 tier 朝向白名单）等实际机器需要时再做；模块数量上下限不进入当前固定图案层，避免在没机器需求前堆伪通用规则。
