# Kuikly 列表项必须生成一个根节点

适用范围为 Kuikly 2.7.0 的 `vfor` 及封装它的 `each`。

当循环项直接创建标题、滚动内容等多个视图，框架在渲染时会因子节点数量不符退出。把相关元素放进一个 `View`，并在该容器设置所需的布局约束。编译可以通过，需打开实际使用循环项的页面复验。

[原始错误与复测记录](../../../openspec/changes/archive/2026-12-02-simplify-category-labels/errors.md)
