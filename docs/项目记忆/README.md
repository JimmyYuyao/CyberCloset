# 项目记忆

接手变更时按模块、关键词或故障症状查找相关记录，结合当前代码、依赖版本和测试结果判断是否适用。各 Agent 从仓库读取同一份索引。

| 类型 | 标题 | 适用范围或检索词 | 来源变更 | 状态 |
| --- | --- | --- | --- | --- |
| 决策 | [决策与错误共用版本化项目记忆](决策/versioned-project-memory.md) | OpenSpec、Git 暂存区、Agent 交接 | `complete-development-spec` · `DEC-01` | 生效 |
| 决策 | [Kuikly 按钮让文字行盒决定高度](决策/kuikly-content-sized-controls.md) | Android、中文截字、导航、按钮、大字号 | `wardrobe-visual-redesign` · `DEC-01` | 生效 |
| 决策 | [先写入新媒体，再提交关联数据](决策/transactional-media-restore.md) | Room、照片、ZIP、异步恢复、失败回滚 | `wardrobe-catalog-backup-guide` · `DEC-03` | 生效 |
| 决策 | [数据库升级和旧备份沿用同一个转换](决策/legacy-catalog-conversion.md) | Room、ZIP 版本、种类扁平化、稳定 ID | `wardrobe-groups-and-spending` · `DEC-01` | 生效 |
| 错误 | [OpenSpec 严格校验报需求正文过长](错误/openspec-long-requirement.md) | OpenSpec 2.2.0、`--strict`、正文超过 500 字符 | `complete-development-spec` · `ERR-01` | 已验证 |
| 错误 | [Kuikly Android 渲染器启动时找不到 RecyclerView](错误/kuikly-recyclerview-runtime.md) | Android、Kuikly、RecyclerView、NoClassDefFoundError | `wardrobe-catalog` · `ERR-03` | 已验证 |
| 错误 | [Kuikly 列表项必须生成一个根节点](错误/kuikly-vfor-single-child.md) | Kuikly、vfor、each、子节点数量 | `simplify-category-labels` · `ERR-02` | 已验证 |

## 登记方式

1. 在当前变更的 `decisions.md` 或 `errors.md` 创建编号条目，记录完整背景、取舍或复现与验证。每条记录分别判断是否值得跨变更复用。
2. 可复用时填写 `加入记忆 = 是` 和 `记忆位置 = docs/项目记忆/决策/<条目名>.md` 或 `docs/项目记忆/错误/<条目名>.md`。条目名使用小写英文、数字和连字符。复用价值较低时填写 `加入记忆 = 否` 并记录 `不入库原因`。
3. 在条目中写明适用范围、结论或处理步骤、已验证结果和原始记录的相对链接。索引加入标题链接、检索词、来源变更、记录编号和状态。链接使用相对于本索引的路径，例如 `[条目](决策/versioned-project-memory.md)`。
4. 将条目、索引和归档纳入同一 Git 提交。长期记忆需修订时更新状态并链接新条目。保留旧提案和已有来源链。写入前去除凭据、生产数据、私有路径和敏感日志。
