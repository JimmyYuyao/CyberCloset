# 集成测试记录

结果 = 通过
命令 = `node --test scripts/workflow.integration.test.mjs`
环境 = Windows、Node.js 24.22.3、OpenSpec 2.2.0、Git for Windows，使用临时 Git 仓库与实际 Git 钩子。
证据 = 1 项集成测试通过，0 项失败。测试完成后能从 `HEAD` 按字节读取已批准的归档提案。

- 实际运行 OpenSpec 创建、状态检查、严格验证和归档，观察审核缺失及实施记录缺失时的依赖状态。
- 使用 `git commit` 验证错误分支与暂存评审缺少接口注释证据时会失败。修正后本地提交成功。
- 受限会话首次启动 Git 的 `sh.exe` 失败，随后在获准的执行环境以同一命令通过，详见 `errors.md` 的 `ERR-02`。
