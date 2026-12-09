# 单元测试记录

结果 = 通过
命令 = `gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest`
环境 = Windows、JDK 17、Gradle 8.9、Android SDK 34，使用工作区无中文映射路径。
证据 = Gradle 报告 `BUILD SUCCESSFUL`。共享层 19 项、Android 端 7 项通过，合计 26 项，失败、错误和跳过均为零。结果目录为 `shared/build/test-results/testDebugUnitTest` 及 `androidApp/build/test-results/testDebugUnitTest`。

`OutfitSuggestionsTest` 的三个用例核对共穿窗口与同日去重、固定锁、推荐类别及同分排序、候选搜索和两种互斥穿法。
