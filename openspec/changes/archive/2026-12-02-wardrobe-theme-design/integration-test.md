# 集成测试记录

结果 = 通过
命令 = `node scripts/android-smoke.mjs emulator-5556`、`node scripts/android-theme-smoke.mjs emulator-5556`、`node scripts/android-catalog-smoke.mjs emulator-5556`、`adb -s emulator-5556 shell am instrument -w com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner`、`node --test scripts/workflow.integration.test.mjs`。
环境 = Windows、雷电 9 的 Android 9 测试实例，900×1600 和 320dpi，使用本地已有的 20 条 QA 样衣档案。临时调整窗口为 360、390 或 320dp。窄屏编辑时使用 1.4 倍字号和临时可见的测试输入法。
证据 = 装机与启动通过。360、390、450dp 均显示三列。450dp 的两列和三列遍历完 20 件、顺序一致、详情照片关联及冷启动列数恢复通过。五种主题应用、分类单一入口、窄屏降列和软键盘上方保存、表单校验通过。既有录入、查询、清除关键词、编辑、主题恢复和删除回归通过。Room 与照片装置测试 2 项通过，Git 钩子集成测试 1 项通过。

- 五套主题的文字、颜色、照片边框、分类标签、录入页及详情截图位于本机 `.local-tools/wardrobe-theme-runtime/`，目录中的 `index.html` 可集中浏览。
- 两列和三列在同一测试分辨率下比较。三列分为 7 行，两列分为 10 行。回归滚动核对实际出现的 20 个封面。恢复原分辨率、字号、输入法和主题后保留试衣搜索结果。
- 检查 APK 包含七个字体文件、六份许可、五张纹样和哥特拱形资源。五套背景、正文、辅助文字和主操作文字的最小核对结果为 5.95∶1。
- 真机与其他 Android 版本未在本次验证范围内。
