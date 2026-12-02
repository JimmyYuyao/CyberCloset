# 集成测试记录

结果 = 通过
命令 = `node scripts/android-smoke.mjs emulator-5556`；`node scripts/android-catalog-smoke.mjs emulator-5556 --categories-only`；`adb -s emulator-5556 shell am instrument -w com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner`；`node --test scripts/workflow.integration.test.mjs`。
环境 = Windows、JDK 17、雷电 9 的 Android 9 测试实例，900×1600 像素、320dpi。
证据 = 调试 APK 安装并启动；分组展开与收起、一个种类一个可点击标签、新增、改名、编辑后仍有关联、迁移取消、确认迁移和空标签删除全部通过。Room 和媒体装置测试 2 项通过，Git 钩子归档集成测试 1 项通过。

- 使用独立的测试种类和测试档案，迁移后从真实衣物详情核对目标为「上装 / 衬衣」，再清理测试档案。只读核验确认剩余测试种类和档案均为零。
- 人工复核分类及种类管理画面，图像保存于本地 `.local-tools/simplify-category-labels/categories.png` 与 `.local-tools/simplify-category-labels/category-editor.png`。
- 此次实屏覆盖雷电 Android 9，实体设备留作后续验收。
