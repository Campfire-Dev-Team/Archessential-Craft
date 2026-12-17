# Plixel 合金材质记录

本轮目标是三种金属锭：导魔秘银锭、镇相钢锭、熔心黄铜锭。秘银原锭、矿石和药剂不在本次替换范围。

## 制作与取舍

使用 `archessential-pixel-art` skill、本机 ComfyUI 8189 的 Plixel SD 1.5 工作流、Aseprite MCP。先手绘透明轮廓参考，再经 512px 图生图和 16×16 限色转换，最后在 Aseprite 整理。

第一轮候选顶部偏尖，第二轮缺少清楚的面分界，均保留作过程记录。采用第三轮 `beveled` 的 e 版本（denoise 0.35）；f 版本重绘强度更高，部分颜色偏离材料预期，未采用。亮边分隔平整顶面和较暗侧面，使外观符合锻造/铸造的实心金属锭。导魔秘银是银青金属，镇相钢是冷灰钢，熔心黄铜是黄铜金；没有透明晶体或自发光效果。

底模 `v1-5-pruned-emaonly-fp16.safetensors`，LoRA `Plixel-SD-1.5.safetensors`，LoRA 强度 0.9，采样器 DPM++ 2M / Karras，24 步，CFG 7。种子分别为 120151、120152、120153。完整正负提示词、参考色板、实际提交图和执行历史均存于 `art_sources/plixel-alloys-20261215/`。

## 文件

- [前后对比](../art_sources/plixel-alloys-20261215/final/comparison.png)
- [最终素材与 Aseprite 源文件](../art_sources/plixel-alloys-20261215/final/)
- [选用素材及生成参数](../art_sources/plixel-alloys-20261215/final/manifest.json)
- [像素与透明通道检查](../art_sources/plixel-alloys-20261215/final/texture_report.json)
- [ComfyUI 工作流与参考图](../art_sources/plixel-alloys-20261215/beveled/)
- [模型来源、校验值与许可](../art_sources/model-manifests/plixel.json)

实际运行工作流和原始生成结果都已留存；这些文件可用于复现和继续调整。三张旧素材以 `_previous.png` 保存，原 0.5.0 图集不覆写。当前资源导出工具会在旧图集之后应用这三张新素材，避免重新导出时回退。

## 验证范围

三张正式材质：16×16、RGBA、二值透明、6 色。物品模型仍引用原资源路径，材质已替换；`build` 成功，JAR 中三张 PNG 与导出文件逐字节一致。已启动隔离测试客户端，在“元质工艺”创造分页观察三种金属锭，未发现贴图缺失。实机截图见[合金创造栏](images/2026-12-15_22.21.19.png)，日志为 `build/v051-build.log` 和 `build/v051-client.log`。本次仅变更合金外观，未修改配方、物品 ID 或游戏逻辑。

Plixel 作者 OVAWARE 和模型许可引用随 JAR 的 `ART_CREDITS.txt` 打包。模型权重不随模组分发。
