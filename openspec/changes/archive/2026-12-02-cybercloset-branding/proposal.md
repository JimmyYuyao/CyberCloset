# CyberCloset 应用图标与名称

变更类型 = feat

## Why

当前 Android 桌面使用系统默认图标，应用显示名为「衣柜」。用户希望安装后可以凭专属图标找到自己的衣柜，同时让手机桌面及应用信息所用名称与项目名 CyberCloset 一致。图标需要在桌面的小尺寸下仍能看出这是衣物管理应用。

## What Changes

- 启动图标采用 [A4 浅紫衣柜](assets/concept-a4.png) 作为当前审核稿。两扇打开的浅紫柜门和挂杆构成衣柜，柜内以奶油白上身和暖杏、玫瑰粉裙摆突出女士连衣裙。对照[小尺寸和桌面遮罩预览](assets/concept-a4-preview.png)审核，选定后以相同构图接入 Android。
- 将 Android 应用显示名改为 `CyberCloset`，保持精确大小写。支持覆盖安装。
- 保存图标原稿及生成说明，在雷电桌面核对实际图标和名称，并重新交付 APK。

## Impact

- 更新 `wardrobe-appearance` 能力、Android 启动资源及 README。
- 包名与存储结构保持兼容。覆盖安装后可以继续打开原有衣柜档案和照片。
