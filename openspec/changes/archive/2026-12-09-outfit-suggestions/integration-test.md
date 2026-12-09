# 集成测试记录

结果 = 通过
命令 = `gradlew.bat --offline :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest` 后，使用 `adb install -r --user 10` 安装验收 APK 和测试 APK，并运行 `adb shell am instrument --user 10 -w -e class com.wardrobe.app.storage.OutfitLookupTest,com.wardrobe.app.storage.WearCalendarTest,com.wardrobe.app.storage.WardrobeStatisticsTest com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner`。
环境 = 雷电 `test`、Android 9、隔离 QA 用户、900×1600、320 dpi。应用 `com.wardrobe.app`，验收版 `0.8.0`，内部版本 13。
证据 = AndroidJUnitRunner 返回 `OK (7 tests)`。从最新版 App 的推荐和替换页面截取了 [推荐图](../../../../androidApp/src/main/assets/user-guide/suggestion-overview.png) 与 [替换图](../../../../androidApp/src/main/assets/user-guide/suggestion-replace.png)。

## 实机验收

- 从燕麦色针织衫发起，推荐显示固定起点和近 180 天已穿两天的组合。以飞行模式重新启动验收，ADB 核对开关为 1。验证打开推荐后开关仍为 1。安装包未声明 `android.permission.INTERNET`。测试后飞行模式恢复为 0。
- 锁定白鞋后切换「试试新搭法」，鞋履留在同一位置。试选短裙后返回保持原下装，再选短裙并确认，只有下装改变。套装编辑预填成员和位置，实机保存成功，独立测试库验证失效成员时整笔创建回滚。
- 「加入日历计划」预选本套成员。保存后提示次数未变。「记一次穿着」确认后生成实际穿着，点「撤销」移除本次记录。
- 从「设置 → 使用教程」打开教程，点目录中的「帮我搭」跳转到新章节。APK 内教程 HTML 和两张 PNG 与仓库文件逐字节一致，图片均可解码且目录链接有效。
