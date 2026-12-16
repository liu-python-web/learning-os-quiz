# Learning OS Quiz — Flow Edition V2.1 · Knowledge

这个版本从 Flow V2.0 分支 `64aeb7c` 继续开发。交付范围是 Android native（Compose），不是仓库中的 Web flavor。预览包沿用 `com.learningos.quiz.debug.features.motion`，versionCode 17。

## 用法

- 「我的 → 知识点」可创建笔记或导入 AI 文本。也可在其他应用选择要保存的纯文本或 Markdown，再从 Android 分享菜单发送给 Learning OS Quiz。预览或编辑后才保存。分享入口不接收文件附件；粘贴需主动操作，不在后台监听剪贴板，不请求 AI 服务。
- 刷题时可从当前题进入关联笔记，查看、添加、修改，或只解除关联。永久删除与解除关联是不同的操作。关联按照题库 ID 与题目 ID 保存，不以展示题号推断关联。参考答案正常显示后，可点「复制参考答案」保留原始公式写法，再在本题笔记中点「从剪贴板粘贴」。
- 「我的 → 外观偏好」可启用墨水屏模式。它是应用级外观和动效降级，不控制设备刷新驱动。关闭后继续使用原有主题、壁纸和动效偏好。
- 移除旧的「手机批注入口」「紧凑选项模式」「读屏辅助优化」「标准导入格式」界面选项。已有批注数据及题库解析协议不随之移除。

## 数据与回退

- 知识点存储与现有题库和学习记录分开。笔记的便携备份与学习数据备份分别操作；不要假定普通题库 ZIP 内包含笔记。
- 覆盖安装取决于设备上的包名、签名证书和版本号。同一包名并不代表可以升级。以前通过临时 CI 调试密钥签名的版本，无法靠现有 APK 或公钥重建原签名。
- 如 Android 报签名冲突，不卸载、不清空旧版。先保留原软件；如需试用，用没有旧包的另一台设备或模拟器。恢复操作前，先分别保存学习数据和知识点，不对原备份做覆盖。
- 新版笔记可包含旧版不理解的字段。不要尝试对现有数据原地降级。保留更新前导出的副本。

## 本地 / Actions 验证入口

```bash
cd apps/android
JAVA_TOOL_OPTIONS=-Drobolectric.dependency.repo.url=https://repo.maven.apache.org/maven2 \
  bash ./gradlew --no-daemon :app:testNativeDebugUnitTest :app:assembleNativeDebug
bash scripts/package-native-debug.sh
```

模拟器、签名对比与真机结果分别记录。以对应提交的 Actions、APK 验签结果和实测附件为准，不把截图或 JVM 用例当作设备验收。
