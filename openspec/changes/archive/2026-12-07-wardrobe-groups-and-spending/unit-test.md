# 单元测试

结果 = 通过
命令 = gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest；node --test scripts/workflow.test.mjs
环境 = Windows、JDK 17、Gradle 8.9、Android SDK 34。
证据 = 共享 11 项、Android 5 项、Node 流程单测 3 项均通过。新增金额测试覆盖跨组去重、待补录、无记录、真实零元、整数分汇总和大额防溢出。
