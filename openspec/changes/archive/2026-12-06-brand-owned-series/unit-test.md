# 单元测试

结果 = 通过
命令 = gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest；node --test scripts/workflow.test.mjs
环境 = Windows、JDK 17、Gradle 8.9、Android SDK 34；使用 ASCII 盘符运行。
证据 = 共享 11 项、Android 3 项、Node 流程单测 3 项均通过。新增品牌测试核对按名称及首字母保留父品牌、同名系列分组以及品牌命中后有序列出子项。
