# 单元测试记录

结果 = 通过
命令 = `gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest`
环境 = Windows，Gradle 8.9 与 JDK 17。
证据 = 共享 15 项、Android 7 项，全部正常，失败、异常和跳过均为 0。Gradle 最终显示 `BUILD SUCCESSFUL`，结果位于对应模块的 `build/test-results/testDebugUnitTest/`。
