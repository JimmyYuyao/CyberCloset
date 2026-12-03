# Android 从 APK 覆盖更新并保留衣柜数据

变更类型 = feat

## Why

用户希望把新的 CyberCloset APK 发给已经安装应用的人，让对方直接更新并继续使用设备上的衣柜。现有交付包使用同一个 Android 包名和同一调试签名，应用内缺少查看当前版本、选择更新包与说明失败原因的入口。衣物、照片和偏好均保存在设备里，更新流程必须保留这些已保存的数据。

## What Changes

- 在「设置 → 应用更新」显示当前版本，提供「从文件选择 APK」入口。用户也可以在手机的文件管理器直接打开收到的新版 APK。安装由 Android 系统确认并覆盖已有应用。
- 应用内先核对候选 APK 的包名、签名和版本。包名或签名不匹配、版本过旧或文件损坏时给出对应提示。取消选择、取消安装或安装失败时保留已保存的数据。
- 首次交付用与已发版本兼容的签名和更高的内部版本号构建。发布前核对候选包与上一版的包名、签名和版本。签名材料独立保管。
- 在雷电使用现有版本建立测试衣柜，执行系统文件入口及应用内入口的实际升级，更新后再次打开并核对衣物、分类、照片、计数和外观偏好。

## Impact

- 新增 `android-app-updates` 能力，涉及 Kuikly 设置页、Android 安装交互、版本配置和发布文档。
- 继续使用 `com.wardrobe.app` 和已有数据位置。日后涉及数据库结构变更时提供兼容迁移。
- 平台条件参见 [Android 应用更新规则](https://developer.android.com/google/play/app-updates) 和 [Room 数据库迁移](https://developer.android.com/training/data-storage/room/migrating-db-versions)。
