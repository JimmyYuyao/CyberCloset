# 单元测试记录

结果 = 通过
命令 = `gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest`
环境 = Windows，Gradle 8.9，JDK 17。使用同一工程路径运行，关闭 Kotlin 与 KSP 增量。
证据 = 共享模块 15 项、Android 模块 7 项，失败、异常和跳过均为 0。Gradle 显示 `BUILD SUCCESSFUL`，XML 位于各模块的 `build/test-results/testDebugUnitTest/`。

新增测试核对闰年、无效日期、周一列位置及跨月跨年的日期步进。现有单元测试覆盖原有 APK 更新、分组树、品牌、金额与排序规则。
