# 单元测试记录

结果 = 通过
命令 = `./gradlew.bat --offline --console=plain :shared:testDebugUnitTest`；`node --test scripts/workflow.test.mjs`。
环境 = Windows、JDK 17、Android SDK 和 Node.js。
证据 = 8 项共享单测和 3 项工作流单测通过。Gradle 结果位于 `shared/build/test-results/testDebugUnitTest/`。

计数用例覆盖增减、零值下限、数字的前导零、空值、负数、小数、非法字符及超范围整数。
