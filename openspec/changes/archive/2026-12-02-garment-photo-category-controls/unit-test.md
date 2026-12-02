# 单元测试记录

结果 = 通过
命令 = `./gradlew.bat --offline --console=plain :shared:testDebugUnitTest :androidApp:assembleDebug`、`node --test scripts/workflow.test.mjs`、`node --check scripts/android-catalog-smoke.mjs`。
环境 = Windows、JDK 17、Gradle、Android SDK 和 Node.js。
证据 = 8 项共享单测和 3 项工作流单测通过，已生成 Android 调试安装包，分类回归脚本语法检查通过。
