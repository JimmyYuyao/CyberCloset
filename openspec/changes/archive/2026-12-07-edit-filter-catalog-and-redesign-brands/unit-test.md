# 单元测试记录

结果 = 通过
命令 = `gradlew.bat --no-daemon --offline --console=plain -Pkotlin.incremental=false -Pkotlin.compiler.execution.strategy=in-process :shared:testDebugUnitTest :androidApp:testDebugUnitTest`
环境 = Windows、JDK 17、Gradle 8.9、Android SDK 34，使用与前次构建一致的临时盘符。
证据 = Gradle `BUILD SUCCESSFUL`。共享模块 13 项、Android 宿主 5 项，共 18 项通过，失败、异常和跳过均为 0。修正窄屏品牌标题后按同一命令复测。报告位于两个模块的 `build/test-results/testDebugUnitTest/`。

`BrandRulesTest` 覆盖拼音和别名匹配、同名分类归属和完整分类数、跨品牌整选和细选切换，以及清除删除项时保留接收种类、购入日期、价格与颜色草稿。现有用例回归文字搜索、金额、日期和相册相关规则。
