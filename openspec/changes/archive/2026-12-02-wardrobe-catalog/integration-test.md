# 集成测试记录

结果 = 通过
命令 = 构建 `:androidApp:assembleDebug` 与 `:androidApp:assembleDebugAndroidTest`，使用 `adb shell am instrument -w com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner`、`node scripts/android-smoke.mjs emulator-5566` 与 `node scripts/android-catalog-smoke.mjs emulator-5566` 的档案和 `--media-only` 两段回归。
环境 = Windows、JDK 17、Gradle 8.9、Android API 35 x86_64 模拟器、CameraX 虚拟后置相机。
证据 = Android JUnit 2 项通过。Kuikly 首页渲染、录入、模糊查询、编辑、冷启动恢复档案和主题、取消及确认删除通过。媒体回归通过快门、确认照片后草稿回填、启动 Android 系统选图与取消返回。

- 借助真实 Room，验证联合日期、价格、类别、颜色与文本条件，验证价格边界、百分号字面匹配、分类迁移、改名与数据库删除。
- 在模拟器导入构造的蓝色样本，验证私有照片副本及缩略图、自动判定为蓝色、删除副本保留原图。
- UI 验证采用模拟器。实体手机照片兼容性、真实样本识色指标及大衣柜的性能目标留作进一步验收。
