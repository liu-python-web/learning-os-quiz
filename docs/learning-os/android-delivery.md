# V0.1 构建、签名与手机安装

## 云端构建

在新 Bash 会话进入仓库根路径后运行。已有依赖缓存可用时离线构建。初次缺少 JVM 测试依赖时，先移除 `--offline` 运行一次，随后再离线验收。Robolectric 的 Android 运行时 jar 首次需要下载。

```bash
source /workspace/learning-os-quiz-android/activate.sh
cd apps/android
gradle --offline --no-daemon :app:testNativeDebugUnitTest :app:assembleNativeDebug
cd ../..
bash apps/android/scripts/package-native-debug.sh
```

普通环境安装 JDK 17、Android SDK Platform 34 和 Build Tools 34.0.0。在 `apps/android` 用 `bash ./gradlew` 替换 `gradle`。Debug APK 原路径为 `apps/android/app/build/outputs/apk/native/debug/app-native-debug.apk`。打包脚本验证签名后在 `apps/android/build/ci-apk/` 集中放置可安装文件、签名报告、SHA-256、源码提交和许可。

## 在 GitHub Actions 构建任意分支

1. 在手机浏览器登录 GitHub，打开仓库的 [Actions](https://github.com/liu-python-web/learning-os-quiz/actions)。需要时切换到浏览器的桌面版视图。新仓库若禁用了 Actions，所有者先启用它。
2. 打开 **Learning OS Quiz Android APK → Run workflow**，在下拉框选择已经包含该工作流的目标分支。如果页面还未显示手动按钮，可由具备 Actions 写权限的账户直接执行 `gh workflow run android-apk.yml --repo liu-python-web/learning-os-quiz --ref 分支名`。
3. 首次评审时，含工作流及 Android 文件变更的 `codex/learning-os-quiz-v*` 分支 push 会启动构建。运行页的 **Artifacts → learning-os-quiz-native-debug** 可下载 ZIP。失败时打开步骤或下载 **learning-os-quiz-android-logs**。产物保留 30 天。
4. 解压 ZIP。确认 APK、`SHA256SUMS.txt`、`APK-SIGNATURE.txt` 一起来自同一个 run。可在电脑终端或手机 Termux 进入解压目录执行 `sha256sum -c SHA256SUMS.txt`。核对 run 的分支和提交。

## 手机安装和迁移

1. 用 Android 8.0 或更新版本的手机从 V0.1 交付入口下载 APK，或从 Actions 产物取出 `Learning-OS-Quiz-native-debug.apk`。打开浏览器下载列表或文件管理器，点击 APK。系统提示时，给当前打开 APK 的应用启用「安装未知应用」，完成后可关闭该权限。
2. 启动「Learning OS Quiz (测试版)」。原版 Shiroha Quiz 可以同时保留。需要复制数据时，先在原版点「我的 → 数据管理 → 导出全部」，把完整 ZIP 保存在手机「下载」。切换到 Learning OS Quiz，在「我的 → 数据管理 → 导入题库」选择该 ZIP。
3. 核对题库数量、抽样题图、错题、收藏及学习记录。将备份放在系统下载目录或其他你能访问的位置。AI 模型和 WebDAV 连接需要在新应用中配置。测试版迁移到正式版也走这一流程。
4. 若导入、题图或 AI 失败，在「我的 → 关于 Learning OS Quiz → 分享诊断报告」打开系统分享。选择文件管理器保存，随后把 TXT 附到 Codex 对话。可同时写下发生错误的操作和手机型号。
5. Android 以包名和签名证书判断覆盖升级。各 GitHub runner 的临时 Debug 证书可能不同，和本地测试证书也可能不同。若测试 APK 提示签名冲突，先从当前测试版导出完整 ZIP 并检查可读，再决定是否移除旧测试版并导入备份。将来的正式 APK 使用 `com.learningos.quiz` 和固定证书。

## 所有者建立长期签名

请在你控制的电脑上生成一次签名密钥，终端会提示输入密码。将强密码留在密码管理器中。对 PKCS12，给密钥和密钥库使用相同密码。在仓库以外保存文件，另做一份独立的加密备份。以后沿用同一个密钥和别名。

```bash
umask 077
mkdir -p "$HOME/.learning-os-signing"
keytool -genkeypair -storetype PKCS12 \
  -keystore "$HOME/.learning-os-signing/learning-os-quiz.p12" \
  -alias learning-os-quiz -keyalg RSA -keysize 3072 -validity 10000 \
  -dname "CN=Learning OS Quiz"
```

在签名目录创建 `release.properties` 并限制为仅自己可读。用文本编辑器填入示例字段的真实值，按 Java properties 格式转义反斜杠。Gradle 路径可用绝对路径，也可相对 properties 文件。

```properties
storeFile=learning-os-quiz.p12
storePassword=填写密钥库密码
keyAlias=learning-os-quiz
keyPassword=填写密钥密码
```

```bash
chmod 600 "$HOME/.learning-os-signing/release.properties"
cd apps/android
gradle --offline --no-daemon :app:exportNativeReleaseApk \
  -PreleaseSigningProperties="$HOME/.learning-os-signing/release.properties"
APK=app/build/outputs/learning-os-quiz/Learning-OS-Quiz-v0.1.0-native-release.apk
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --verbose --print-certs "$APK"
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump badging "$APK" | head -n 1
sha256sum "$APK"
```

保存正式证书的 SHA-256 指纹，与 APK 文件的 SHA-256 分开记录。另存 `app/build/outputs/mapping/nativeRelease/mapping.txt`，用来还原正式版诊断报告中的混淆栈。每版提高 `versionCode`，确认包名为 `com.learningos.quiz`、证书指纹和上一正式版一致、v2 签名有效。在有备份的测试手机上覆盖安装并核对学习数据，再由所有者决定发布。当前 Actions 构建仅用临时 Debug 签名，正式签名在所有者电脑上执行，无需 GitHub Secrets。
