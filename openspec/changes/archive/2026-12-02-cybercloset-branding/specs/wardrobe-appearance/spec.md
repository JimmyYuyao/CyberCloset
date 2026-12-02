## ADDED Requirements

### Requirement: Android 桌面显示 CyberCloset 品牌标识

Android 应用必须（MUST）在桌面及系统应用信息中使用显示名称 `CyberCloset`，并提供经人工审核、以浅紫衣柜和柜内女士连衣裙为主体的专属图标。柜门、衣柜与裙装轮廓在系统圆形、圆角方形遮罩和旧版图标样式下均可辨。

#### Scenario: 安装后从桌面识别衣柜应用

- **GIVEN** Android 设备已安装 CyberCloset
- **WHEN** 用户在桌面、应用列表或系统应用信息查看应用
- **THEN** 显示名称为 `CyberCloset`，且应用桌面图标具有可辨认的衣柜主题标识

#### Scenario: 从现有衣柜版本覆盖升级

- **GIVEN** 同一设备的原版本已有衣物和照片
- **WHEN** 用户覆盖安装带有新名称和图标的兼容 APK，再从桌面打开应用
- **THEN** 应用可通过新图标和名称启动，原有衣物及关联照片仍可查看
