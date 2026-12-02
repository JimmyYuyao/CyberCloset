# 集成测试记录

结果 = 通过
命令 = `./gradlew.bat --offline --console=plain :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest`；`adb -s emulator-5556 shell am instrument -w com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner`；`adb` 安装覆盖、界面触控、截图及限定测试档案的 SQLite 只读比对；`node scripts/android-catalog-smoke.mjs emulator-5556 --media-only`；`node --test scripts/workflow.integration.test.mjs`。
环境 = 雷电 Android 9，900 × 1600 像素，华丽欧式主题。测试使用独立衣物档案和七张可辨别的样衣照片。
证据 = Android 装置测试 4 项通过，OpenSpec 与 Git 钩子集成测试 1 项通过。相册的界面状态和数据库顺序一致，覆盖升级、满额替换、取消和重启。

## 同一件衣物的多图验收

| 步骤 | 实际结果 |
| --- | --- |
| 系统选图一次选择五张 | 出现五个缩略图，依次点开可预览第 1 至第 5 张。满额不展示添加入口。保存前无正式引用，保存后五个引用唯一。 |
| 满五张时替换首图 | 第 1 张引用更换并继续用作封面，第 2 至第 5 张引用及位置不变。 |
| 满五张时替换第 3 张 | 仅第 3 张引用更换，封面和其他位置不变。 |
| 取消系统选图，再修改相册并放弃 | 系统返回后仍选中原照片。放弃移除操作后，正式相册仍保留五张及原顺序。 |
| 将第 3 张设为封面并删除第 5 张 | 保存后按原第 3、1、2、4 张排列。强制停止并重新打开应用后，封面和四张顺序保持。 |
| 核对系统原图 | 完成验收并删除专用档案后，七张系统选图测试文件均可读取。 |

## 尺码、计数和迁移

- 详情显示尺码 `165/84A`，次数初值为零。点减一仍为零，依次加、加、减、加得到两次。空值显示校验提示，保持两次。直接输入 12 次后，关闭并重启应用仍显示 12 次。
- Room 装置测试额外覆盖尺码清空、20 个并发增量、超额相册事务回滚和保存后重开。真实覆盖安装时数据库第 1 版升级为第 2 版，升级前后的档案和照片数量相同，旧档案的尺码为空、次数为零。
- App 内拍照回归通过。使用 CameraX 拍摄后打开系统选图器并退出，草稿仍保留一张，可预览、保存为衣物封面并删除测试档案。
- 五张实测截图与重启截图保存在本地工作区的 `.local-tools/wardrobe-theme-test/album-five.png` 和 `.local-tools/wardrobe-theme-test/album-after-restart.png`。
