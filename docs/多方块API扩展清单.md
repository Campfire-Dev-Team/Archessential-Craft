# 多方块 API 扩展清单

> 日期：2026-12-28
> 现状基线：[多方块框架](多方块框架.md)（PR #21，`main` `1cb714f`）。
> 设计依据：[多方块结构实现研究](多方块结构实现研究.md)。

## 一句话结论

现在的 `multiblock` 包是**可用的最小固定模板层**：固定 3D 图案、四向旋转、单控制器生命周期、事件驱动重验。它还没有 tier 升级、可选模块、端口代理和动态 validator；这份清单按“先改匹配模型，再扩玩法，最后做端口和工具”的顺序排列。

## P0：先升级结构定义与匹配结果

> 不做这一步，tier 升级和可选模块都会退化成在具体机器里写 if/hack。

- [ ] **引入 `MultiblockMatch` 结果对象**：除了 `FORMED/INVALID/NOT_LOADED`，还返回 `tier`、`matchedModules`、格子角色、错误列表、匹配朝向。现有 `MultiblockValidation` 保持兼容或提供迁移层。
- [ ] **把 validator 抽象成策略接口**：固定图案实现为 `FixedPatternValidator`；以后可接动态尺寸、标签连通、可重复模块等 validator，不改控制器。
- [ ] **多图案/多候选解析**：同一控制器可注册多个 Definition 或候选图案，按优先级和匹配结果选最佳；明确多个候选同时匹配时的冲突规则。
- [ ] **升级体系**：`MultiblockFamily`（一个机器的 tier 1/2/3）+ `TierDefinition`；替换主要方块后选出最高有效 tier。
- [ ] **升级/降级的状态迁移规则**：明确升级只换外壳还是换控制器方块。若换控制器，库存、进度、能量要迁到新 BE 且不能重复掉落；建议第一版规定控制器唯一、升级只换结构件。
- [ ] **tier 进入控制器生命周期**：`FORMED(tier=2)` 或 `onTierChanged(old,new)`；tier 改变不应简单当成先拆再建，以免瞬间取消任务或让能力失效。
- [ ] **可选模块/附加结构**：模块定义（`ModuleDefinition`）、可选格子/子图案、min/max 数量、互斥规则、匹配后返回 `matchedModules`。
- [ ] **区分可选语义**：`any()` 只表示“这一格必须存在但任意方块”；还要支持“可以不存在”“最多 N 个”“需要同类模块至少 2 个”等规则。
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
- 代码注册：`MultiblockRegistry.register(new MultiblockDefinition(id, pattern))`。
- 纯函数 `MultiblockValidator`：返回 `FORMED / INVALID / NOT_LOADED`、全部 parts 和 mismatch 坐标/期望/实际。
- `MultiblockControllerBlockEntity`：事件驱动 dirty、下一 tick 合并校验、未成形每 20 tick 重试、区块 `PENDING`、读档重验、状态回调。
- `MultiblockControllerTracker` + `MultiblockEvents`：放置/破坏/邻居通知/爆炸只标记包围盒覆盖到的控制器。
- 测试夹具演示能力门禁：只有 `FORMED` 暴露能力，失效时旧 `LazyOptional` 失效。

## 范围限制（当前明确没有）

- 没有镜像、动态尺寸、NBT 模板、JSON/数据包定义。
- 没有 tier/升级、状态迁移、多套候选图案按优先级择优。
- 没有可选模块、附加结构、重复模块数量约束。
- 没有通用端口/仓室代理、自动推拉、容器返还、溢出事务。
- 没有自动加载区块、客户端预览/同步。

## 建议的下一步

近期只选一条主线扩展，不同时铺开：

1. **Tier 升级**：先定义 `MultiblockFamily` / `TierDefinition` / `MultiblockMatch`，规定控制器唯一、只替换结构件，实现 tier 切换和状态迁移；配一个 2 级测试夹具。
2. **可选模块**：先给 Pattern 增加 optional/module 语义，扩展校验结果和 `onStructureStateChanged` 的匹配摘要，做加装模块改变容量/效果的测试。
3. **端口 I/O**：等实际机器需要“从某面接线”时，再加只代理、不存库存的 port；先用控制器能力验证完整生命周期。

三者都需要先完成 P0 的 `MultiblockMatch`/策略 validator 重构，避免继续在固定模板 API 上堆特殊分支。
