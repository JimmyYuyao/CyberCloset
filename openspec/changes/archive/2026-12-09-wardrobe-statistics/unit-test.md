# 单元测试记录

结果 = 通过
命令 = `gradlew.bat --offline :shared:testDebugUnitTest :androidApp:testDebugUnitTest`
环境 = Windows，Gradle 8.9，JDK 17。
证据 = 共享模块 16 项、Android 宿主 7 项。两边的 JUnit XML 均显示失败、异常和跳过为 0。Gradle 构建成功。

新增用例覆盖主风格清除、边缘空白、名称上限、控制字符和「未标注」保留名称。已有测试继续覆盖价格溢出与零元、穿着累计、日期、成本、分组路径和 APK 更新判定。
