# 集成测试记录

结果 = 通过
命令 = `node scripts/android-smoke.mjs emulator-5556`；`node scripts/android-catalog-smoke.mjs emulator-5556` 及 `--media-only`；`adb shell am instrument -w com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner`；`node --test scripts/workflow.integration.test.mjs`。
环境 = Windows、JDK 17、雷电模拟器 9 的 Android 9 测试实例，900×1600 像素和 320dpi。窄屏改为 640×1280 像素及 1.4 倍字号，测试后恢复。软键盘测试使用临时 240dp 系统输入法。
证据 = APK 安装及首页渲染通过；衣物录入、名称模糊匹配、无结果清除、编辑、主题冷启动恢复及删除通过；拍照、启动及取消系统选图、草稿预览、实际封面和测试数据清理通过；Room 与照片 Android 装置测试 2 项通过；Git 钩子归档集成测试 1 项通过。

## 界面验收

- 在雷电核对空衣柜、筛选、录入和底部导航。筛选、首次添加、保存和三个导航目标的触控范围均至少 48dp，当前页面的图标底形随导航更新。
- 在普通和 320dp 窄屏下检查中文文字。1.4 倍字号只应用一次，空态图片区缩短后主操作完整可见。
- 检查原生输入法打开后页面高度缩短，普通和大字号下保存栏均位于键盘上方。常规拼音输入法在该模拟器上只有焦点没有可见表面，验收采用临时测试输入法。验证后恢复原主题、原输入法和屏幕设置。
- 实际截图证据留在本地 `.local-tools/wardrobe-design-test/`。包含首页 `home.png`、录入 `editor.png`、筛选 `filter.png`、窄屏 `large-home.png`、普通键盘 `keyboard.png` 和窄屏键盘 `large-keyboard.png`。
- 权限、Room 和照片副本使用 Android 模拟器测试。当前结果覆盖 Android 9，实体设备键盘与真实相册内容留作后续设备验收。
