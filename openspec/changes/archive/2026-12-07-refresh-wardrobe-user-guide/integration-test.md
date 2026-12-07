# 集成测试记录

结果 = 通过
命令 = `gradlew.bat :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest :androidApp:assembleRelease`，`node scripts/check-apk-update.mjs <旧 APK> <Release APK>`，`adb shell pm install -r --user 10 <APK>` 和 `adb shell am instrument --user 10 -w com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner`。另外通过雷电窗口实操离线教程。
环境 = Windows、Android SDK 34、雷电实例 `test`、Android 9、隔离测试用户。升级前后均为 0.3.0，内部版本 7 → 8。
证据 = Gradle Release 构建及 `lintVitalRelease` 成功，装置测试 `OK (6 tests)`。Release 实际安装包与待交付 APK 的 SHA-256 相同。两份手册的十章入口、步骤、15 张图和图注对应，APK 中的 HTML 及图片与仓库文件逐字节一致。

| 场景 | 实际结果 |
| --- | --- |
| 覆盖安装 | 旧 APK 与 Release 包名和证书相同，安装成功。首次进入看到「更新已完成，衣柜已就绪。」及四件原测试衣物，原封面可见。 |
| 筛选内维护目录 | 配图采集时以相同 0.3.0 界面验证衬衣选择在编辑返回后保留，品牌入口与整选独立。选择优衣库 AIRism，返回品牌列表点「完成」，回到筛选点「应用筛选」后首页更新。 |
| 套装和购入统计 | 配图采集时验证三件成员与已保存的搭配位置。选择两个存在重叠衣物的分组后显示四件、已记录金额 ¥330.00，手选两件后显示 ¥230.00。 |
| 应用内图文教程 | 禁用 WLAN 后从设置进入现有安装的 Release 教程，目录显示十章。购入统计跳转后可看分组去重步骤、¥330.00 示例、实屏图及图注，「返回目录」有效。开启飞行模式后从目录跳到分组与套装，步骤与实屏配图可见。 |

工作流集成回归使用 `node --test scripts/workflow.integration.test.mjs`，临时 Git 仓库的一项钩子验证通过。
