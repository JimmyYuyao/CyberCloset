# 单元测试记录

结果 = 通过
命令 = `./gradlew.bat --offline --console=plain :shared:testDebugUnitTest`；`node --test scripts/workflow.test.mjs`。
环境 = Windows、JDK 17、Gradle、Kotlin、Node.js。
证据 = 共享目录规则四项和 Kuikly 路由一项通过，失败和错误均为零。流程单测三项通过，覆盖审核指纹、分支、验收记录和项目记忆。

Kotlin 测试报告位于 `shared/build/test-results/testDebugUnitTest/`。构建同时生成调试 APK 与 Android 装置测试 APK。
