# OpenSpec 严格校验报需求正文过长

已在 OpenSpec 2.2.0 验证。向同一个 `### Requirement` 正文加入完整阶段表、编码示例或长清单时，`openspec validate <变更ID> --strict` 可能把「Requirement text is very long (>500 characters)」作为失败报告。

保留一段可验证的义务来描述需求。将阶段表、准则或示例放入对应的 `#### Scenario`，在场景中用条件、事件与可验证结果交代它们的用途。独立行为也可拆成单独需求。完成调整后重跑严格校验，并用 `openspec show <变更ID> --json --deltas-only` 核对解析结果。

本项目修订后严格校验通过，CLI 能读取变更的 6 项需求和 14 个场景。

[来源变更的错误记录](../../../openspec/changes/archive/2026-12-02-complete-development-spec/errors.md) · [原始提案](../../../openspec/changes/archive/2026-12-02-complete-development-spec/proposal.md)
