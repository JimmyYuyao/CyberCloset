# 单元测试

结果 = 通过
命令 = gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest；node --test scripts/workflow.test.mjs
环境 = Windows、JDK 17、Gradle 8.9、Android SDK 34；使用临时 ASCII 盘符运行构建。
证据 = Kotlin 13 项通过，共享层 10 项、Android 3 项。Node 流程单测 3 项通过。

Android 更新单测检查同签名新版、错误包名、签名缺失或不一致、同版更新和降级拒绝。共享单测覆盖目录、品牌、成本、网格和路由。
