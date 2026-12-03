# Learning OS Quiz 开发指南

- 从仓库根目录开始。Cloud Android 会话优先执行 `source /workspace/learning-os-quiz-android/activate.sh`，再进入 `apps/android` 使用现有 Gradle 8.7。其他环境使用 `bash ./gradlew`。
- 交付范围是 Android `native`。上游 Web 和 `web` flavor 共存维护。沿用 Kotlin namespace 及上游版权、GPL v3 和第三方署名。
- 发布包使用 `com.learningos.quiz`。开发测试包使用 `com.learningos.quiz.debug`。发布版本递增 `versionCode`，保留同一个正式签名证书。签名文件和密码存于仓库外。
- 题库、错题和学习历史采用本地优先存储。跨应用通过明确导出/导入迁移。保留旧备份可读性，修改数据结构时验证带图片、错题和学习记录的迁移。
- 诊断记录只接受固定类别、受控类型/状态码及经过限制的异常类型和应用栈。避免写入文件路径、异常原文、题库、请求/响应、用户配置及凭据。
- 在独立分支提交并审核变更。Android 交付前运行 `:app:testNativeDebugUnitTest` 和 `:app:assembleNativeDebug`，用 Build Tools 34.0.0 检查包名、版本和 v2 签名，生成 SHA-256。分别记录本地、GitHub Actions、Android 实机验证结果。
- [V0.1 工程档案](docs/learning-os/v0.1.md)记录架构、功能对照、验收标准和路线图。[构建与手机安装](docs/learning-os/android-delivery.md)包含运维步骤。
