# 单元测试记录

结果 = 通过
命令 = `gradlew.bat --offline :shared:testDebugUnitTest --rerun :androidApp:testDebugUnitTest --rerun`。本机显式关闭 Kotlin 和 KSP 增量并保持同一构建路径。
环境 = Windows、Gradle 8.9、JDK 17。
证据 = Gradle `BUILD SUCCESSFUL`。共享模块 13 项、Android 模块 7 项，全部通过，失败、异常和跳过均为 0。最后一次衣物卡片改版后按同一任务复测。XML 结果位于两模块的 `build/test-results/testDebugUnitTest/`。

新增测试验证四级树的路径、相同前缀和数字名称顺序、层级上限、套装叶节点以及拒绝循环和悬空父级。现有单元测试覆盖目录与查找、网格、页面路由、统计金额和 APK 升级判定。
