# 单元测试记录

结果 = 通过
命令 = `./gradlew.bat --offline --console=plain :shared:testDebugUnitTest :androidApp:assembleDebug`、`node --test scripts/workflow.test.mjs`，并用 Pillow 核对图标尺寸和透明边缘。
环境 = Windows、JDK 17、Android SDK 34、Node.js、Python。
证据 = 8 项共享单测与 3 项工作流单测通过，Gradle 构建成功。五档旧版图标尺寸正确，432 × 432 像素自适应前景的外缘透明且中心不透明。
