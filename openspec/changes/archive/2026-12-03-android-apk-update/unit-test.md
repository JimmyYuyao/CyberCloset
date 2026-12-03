# 单元测试记录

结果 = 通过
命令 = `./gradlew.bat --offline :androidApp:testDebugUnitTest :shared:testDebugUnitTest :androidApp:assembleDebug`、`node --check scripts/check-apk-update.mjs`。
环境 = Windows、JDK 17、Gradle、Android SDK。
证据 = Android 更新规则 3 项和共享逻辑 8 项通过。验证匹配且更新的 APK、不同包名、不同或缺失签名、同版本及降级。
