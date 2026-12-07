# 单元测试记录

结果 = 通过
命令 = 从 Gradle 的 `testDebugUnitTest` 获取两个模块已编译的测试类与依赖路径，然后分别执行 `java -cp <测试类路径> org.junit.runner.JUnitCore <测试类>`。
环境 = Windows、JDK 17、Gradle 8.9、JUnit 4.13.2。
证据 = 共享模块 `OK (13 tests)`，Android 宿主 `OK (5 tests)`。合计 18 项通过。

共享模块覆盖品牌查询、种类筛选、衣柜网格及页面路由。Android 宿主覆盖购入金额汇总及覆盖更新判定。静态文档校验对比两份手册的 10 章目录和步骤、15 张图片及替代文字，九张截图与本次雷电原图逐字节一致。

`node --test scripts/workflow.test.mjs` 的 3 项流程条件验证通过。
