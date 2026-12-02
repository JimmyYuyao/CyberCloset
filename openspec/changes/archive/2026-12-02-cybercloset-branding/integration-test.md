# 集成测试记录

结果 = 通过
命令 = `aapt dump badging`、`adb -s emulator-5556 install -r`，使用 `uiautomator` 核对启动器和应用信息，并用只读 SQLite 查询核对升级前后的档案汇总。
环境 = 雷电 Android 9，900 × 1600，Launcher3，调试 APK。
证据 = APK 的应用名为 CyberCloset，清单加载自适应图标。雷电桌面的 A4 可见，点击后进入已有衣柜。系统应用信息显示完整 CyberCloset，桌面的单行文字缩写为 CyberClose...，无障碍名称为 CyberCloset。覆盖安装前后均为 22 件衣物、21 张照片。

雷电图标截图位于本地工作区 `.local-tools/cybercloset-launcher-icon.png`。旧版五档 PNG 已核对格式及尺寸。
