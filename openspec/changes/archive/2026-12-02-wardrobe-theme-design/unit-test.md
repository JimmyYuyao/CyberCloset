# 单元测试记录

结果 = 通过
命令 = `./gradlew.bat --offline --console=plain :shared:testDebugUnitTest`；`node --test scripts/workflow.test.mjs`。
环境 = Windows、JDK 17、Gradle、Kotlin、Node.js。
证据 = 共享目录规则 4 项、网格 2 项、Kuikly 路由 1 项均通过。工作流单测 3 项通过。

XML 结果位于 `shared/build/test-results/testDebugUnitTest/`。本次构建同时生成正式调试 APK 和装置测试 APK。
