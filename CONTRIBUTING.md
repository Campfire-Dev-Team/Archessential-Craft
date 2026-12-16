# 参与开发

先读 [代码开发交接](docs/开发交接.md)。使用 Java 17 和仓库内 Gradle Wrapper；开发环境会自动下载 Forge 与 Patchouli。

提交 Pull Request 前运行：

```bash
python tools/validate_resources.py
bash gradlew --no-daemon build runGameTestServer
```

Windows 使用 `gradlew.bat` 或 `gradlew17.ps1`。涉及材质/UI 的变更还需要客户端实机验收，自动测试不验证视觉效果。

更新版本时同步添加中文优先的 `docs/versions/<version>.md`。禁止无迁移方案修改注册 ID、物品数据或存档格式。不要提交本地缓存、游戏存档、凭据和模型权重。
