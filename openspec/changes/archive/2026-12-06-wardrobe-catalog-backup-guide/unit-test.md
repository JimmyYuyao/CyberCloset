# 单元测试

结果 = 通过
命令 = gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest；node --test scripts/workflow.test.mjs
环境 = Windows、JDK 17、Gradle 8.9、Android 编译 SDK 34，使用临时 ASCII 盘符运行 Gradle。
证据 = Kotlin 13 项通过（共享 10 项、Android 3 项），均无失败和错误。Node 流程单测 3 项通过。

新增共享用例验证品牌名称、别名、拼音首字母、无字母分组、单次成本四舍五入、零元、零次及总价未知。其他单测继续覆盖衣柜目录、网格、路由和 APK 更新。
