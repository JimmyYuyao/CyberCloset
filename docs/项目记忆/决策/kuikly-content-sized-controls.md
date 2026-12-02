# Kuikly 按钮让文字行盒决定高度

适用范围为 Kuikly Android 上带中文标签的按钮及底部导航。

根据宿主字号比例计算文字尺寸和行高，再以对称的上下内边距保证 48dp 触控目标。标签有多行时容器跟随内容增长。底栏由图标容器和独立文字组成。核对真实截图中的基线、容器和触控范围，辅助功能树可用于定位控件。

Kuikly 2.7.0 Android 版需用 `useDpFontSizeDim()` 指定已换算的字体尺寸按 DP 解释。仅给 `fontSize` 关闭 Kuikly 的逻辑倍率，Android 仍会按 SP 再应用系统字号。

至少回归普通字号、窄屏大字号、系统导航栏及编辑页打开输入法几个场景。[原始设计与验证记录](../../../openspec/changes/archive/2026-12-02-wardrobe-visual-redesign/decisions.md)
