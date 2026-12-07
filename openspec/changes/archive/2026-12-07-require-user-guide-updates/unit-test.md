# 单元测试记录

结果 = 通过
命令 = `node --test scripts/workflow.test.mjs`、`openspec schema validate wardrobe-workflow --json`，以及本地 Markdown 与技能静态验证。
环境 = Windows、Node.js、Git、OpenSpec 和 Python。流程单测使用临时测试仓库。
证据 = 3 项工作流单测全部通过，覆盖审核指纹与分支、实施任务和放行证据、暂存归档与项目记忆。OpenSpec 工作流 schema 校验无问题。解析 5 份项目文档，核对 51 条本地链接、流程图的 5 个节点与分支、离线教程的 9 张图片。六项技能 387 份文件通过来源和内容比对。
