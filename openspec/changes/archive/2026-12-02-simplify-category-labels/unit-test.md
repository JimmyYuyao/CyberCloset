# 单元测试记录

结果 = 通过
命令 = `./gradlew.bat --offline --console=plain :shared:testDebugUnitTest`；`node --test scripts/workflow.test.mjs`。
环境 = Windows、JDK 17、Gradle、Kotlin、Node.js。
证据 = 目录逻辑 4 项及 Kuikly 路由 1 项通过，零失败及错误。工作流单元测试 3 项通过。

Kotlin XML 结果位于 `shared/build/test-results/testDebugUnitTest/`。同次构建生成 Android 调试及装置测试 APK。
