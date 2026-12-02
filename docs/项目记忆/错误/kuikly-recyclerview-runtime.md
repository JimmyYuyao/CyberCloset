# Kuikly Android 渲染器启动时找不到 RecyclerView

适用于当前使用 Kuikly `2.7.0-2.1.21` 的 Android 宿主。编译通过但首页未显示时，先检查设备的崩溃缓冲区。

如果 `KuiklyRenderViewBaseDelegator` 初始化时报 `NoClassDefFoundError: androidx.recyclerview.widget.RecyclerView`，核对宿主的 `debugRuntimeClasspath` 是否包含 RecyclerView。当前宿主显式声明了 `androidx.recyclerview:recyclerview:1.3.2`，重建并安装后，模拟器能够实际渲染 Kuikly 首页。

[来源变更的错误记录](../../../openspec/changes/archive/2026-12-02-wardrobe-catalog/errors.md)
