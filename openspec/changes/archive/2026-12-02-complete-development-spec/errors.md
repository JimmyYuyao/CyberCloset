# 错误记录

记录结论 = 有记录

## ERR-01 OpenSpec 严格校验拒绝过长的需求正文

阶段与环境 = 创建需求，OpenSpec 2.2.0，Windows。
症状与复现 = 将八阶段表格、接口注释示例等写入需求正文，运行 `openspec validate complete-development-spec --strict`，四项需求因正文超过 500 字符触发警告并返回失败。
影响 = 阻止规格送审，需调整可机读规格的结构。
原因或调查状态 = 严格校验会将过长的需求正文警告视为失败，场景部分可承载对应的详细表格和示例。
处理 = 将详细规则移到各自场景下，保留简洁的需求正文，并核对 CLI 能解析全部内容。
复测 = `openspec validate --all --strict` 通过，CLI 检出 6 项需求及 14 个场景。
加入记忆 = 是
记忆位置 = docs/项目记忆/错误/openspec-long-requirement.md

## ERR-02 受限 Windows 会话中的 Git 钩子无法启动

阶段与环境 = 集成测试，受限 Windows 工具会话与 Git for Windows。
症状与复现 = 在受限会话运行 `node --test scripts/workflow.integration.test.mjs`，临时仓库首次提交启动 `sh.exe` 时返回 `NtCreateDirectoryObject` 和 `0xC0000022`。
影响 = 实际 Git 钩子尚未运行，首次集成测试无法验证交付。
原因或调查状态 = 同一测试命令在获准的非沙箱执行中成功，表明失败由当前会话权限引起。
处理 = 在获准的会话中使用相同命令和相同钩子重跑。
复测 = 集成测试 1 项通过，未跳过 Git 钩子，错误分支和缺少注释证据的提交被拦截。
加入记忆 = 否
不入库原因 = 当前受限执行环境的故障，已经在本次测试记录保留命令和恢复情况。
