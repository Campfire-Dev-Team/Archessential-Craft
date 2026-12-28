# 多方块 API 扩展清单

> 日期：2026-12-28（P0 完成后更新）
> 现状基线：[多方块框架](多方块框架.md)（PR #21 的固定图案层 + P0 扩展）。
> 设计依据：[多方块结构实现研究](多方块结构实现研究.md)。

## 一句话结论

`multiblock` 包现在不止是最小固定模板层：P0 已完成富匹配结果、可插拔 matcher、tier 家族升级和固定位置可选模块基础。端口代理、通用 I/O 封装、分层约束更复杂的模块和客户端同步还没有做，下面按“先改匹配模型，再扩玩法，最后做端口和工具”的顺序保留清单。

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

- [ ] **通用能力路由/门禁 helper**：减少每个机器手写 `LazyOptional` invalidate/rebuild；只在可用状态暴露。
- [ ] **tier/模块进入能力计算**：容量、槽数、可用配方、每 tick 处理量由 `tier` 和 `matchedModules` 决定，而不是具体机器里散落的 if。
- [ ] **端口/仓室代理**：`MultiblockPortBlockEntity` 只存相对位置和控制器引用；输入/输出总线、流体口、能量/魔力口；同一控制器唯一库存。
- [ ] **外部 I/O 包装器**：输入槽不可抽、输出槽不可灌、容器槽单独处理、job 预留期间锁输入、`side == null` 语义明确。
- [ ] **事务与溢出策略**：先模拟再提交；输出满暂停；流体满保留；拆除结构时只掉一次；升级不复制库存。
- [ ] **重叠/多控制器所有权**：两个结构共享方块、两座机器争夺同一方块时的拒绝/归属规则；升级期间保留同一份所有权。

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
- 富匹配结果 `MultiblockMatch`：`FORMED / INVALID / NOT_LOADED`、tier、全部 parts、mismatch 坐标/期望/实际、`matchedModules`；`MultiblockValidator` / `MultiblockValidation` 保留为兼容入口和视图。
- 可插拔 `MultiblockMatcher`，固定图案实现为 `FixedPatternMatcher`。
- tier 家族：`MultiblockFamily` / `TierDefinition` 从高到低解析、`currentTier()`、`onTierChanged`；升级只换结构件并保持控制器实例。
- 固定位置可选模块：`pattern.optional(...)` 整组存在或整组缺席，带 `matchedModules` 与 `onMatchedModulesChanged`。
- `MultiblockControllerBlockEntity`：事件驱动 dirty、下一 tick 合并校验、未成形每 20 tick 重试、区块 `PENDING`、读档重验、状态/tier/模块回调。
- `MultiblockControllerTracker` + `MultiblockEvents`：放置/破坏/邻居通知/爆炸只标记包围盒覆盖到的控制器。
- 测试夹具演示能力门禁：只有 `FORMED` 暴露能力，失效时旧 `LazyOptional` 失效。
- 6 项 `MultiblockGameTests`（项目共 31 项）：四向坐标、自定义 matcher、成形/失效/能力门禁/合批校验、朝向重验、tier 升级与降级、可选模块出现/消失回调、可选模块整组语义。

## 范围限制（当前明确没有）

- 没有镜像、动态尺寸、NBT 模板、JSON/数据包定义；自定义 matcher 目前仍受固定 Pattern 包围盒限制。
- 没有换控制器方块时的状态迁移/掉落事务；升级只换结构件。
- 可选模块只支持固定位置整组全有或全无；没有 min/max 数量、互斥、重复模块阵列、子图案或偏移拼接。
- 没有每 tier 的旋转/镜像白名单；也没有脱离 tier 家族的通用多候选优先级。
- 没有通用端口/仓室代理、自动推拉、容器返还、溢出事务。
- 没有自动加载区块、客户端预览/同步。

## 建议的下一步

P0 已完成（见上）。接下来按 P1 顺序推进，仍然一次只落一条主线：

1. **能力路由/门禁 helper 与 tier/模块参数**：先做让具体机器少写样板、并能用 `currentTier()` / `matchedModules` 计算容量和槽数的通用辅助。
2. **端口/仓室代理与外部 I/O 包装**：只代理、不存库存；输入/输出权限、容器槽、job 预留、溢出事务和重叠所有权一起定义。
3. **P2 稳定性与可观测性**：结构化错误、批量预算、状态型过滤、完整区块/存档测试、客户端同步、调试/预览和 API 整理。

模块数量上下限、互斥、重复阵列和每 tier 的朝向白名单等 P0 余项，等实际机器提出需求时再加，不先堆进固定图案层。
