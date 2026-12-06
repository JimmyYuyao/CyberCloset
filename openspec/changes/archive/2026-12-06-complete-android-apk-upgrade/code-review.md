# 代码评审

结论 = 通过
评审人 = Codex
评审依据 = 对照两项增量需求检查启动门禁、Room 原有迁移入口、读取失败重试、覆盖安装身份校验、缓存范围及真实雷电验收。
接口注释检查 = 通过
接口注释证据 = WardrobeBackend.completeStartup() 与 AndroidWardrobeBackend.completeStartup() 均有独立中文 KDoc，写明调用时点、返回语义或线程。ApkUpdates.completeStartup() 写明私有清理与 IO 约束。

- 首次读取成功前共享界面仅允许退出或重试。普通搜索故障仍可重新查询，不重跑升级判定。
- 覆盖安装使用原有应用 ID、签名和本地数据目录。应用内部清理匹配私有 APK 文件名、应用 ID 和内部版本号。
- 再次打开时版本已确认，不重复提示。缓存维护遇到异常时留待再次启动处理。
- README 与应用内、外教程同步安装及首次读取步骤。
