# 完善项目文档交付与仓库技能管理

变更类型 = fix

## Why

当前开发流程要求同步受影响的文档，离线教程规格也要求教程内容与交付界面一致。现有流程缺少检查 README、`docs/` 和应用内教程的一致做法。入口或操作步骤改变后，读者可能按过期说明操作。此前的设计技能也主要通过外部链接引用，换用 Agent 后难以复用当时的文件和参考资料。

## What Changes

1. 新增或修改用户可使用的功能时，在同一变更中更新 `README.md` 的对应摘要或入口、`docs/` 的用户教程及受影响的专题文档，以及应用内离线教程。规划时列出文档和图示，实施时对照源码、配置和实际界面更新，评审时核对可操作性，归档提交时一并交付。
2. 编写或修改仓库 Markdown 文档前必须加载并应用 `technical-documentation`。按读者任务写明必要的前置条件、操作、结果、限制和常见异常。为关键界面操作配实测截图，为适合图解的流程或结构提供流程图或示意图，并核对图注、替代文字和相对链接。
3. 在 `AGENTS.md`、`README.md` 和 `docs/开发流程.md` 写明流程与技能入口。移动界面设计和评审加载 `mobile-design`。实施和评审记录说明使用的技能、文档路径及验证证据。
4. 将 `technical-documentation`、`mobile-design` 及项目历史中实际参考的 `mobile-uiux-pro-max`、`design-app-icons`、`architecture-designer`、`kuikly-ui-framework` 纳入 `.agents/skills/`。每项保留 `SKILL.md` 和适用的配套文件，记录上游地址、固定版本、许可证及适用场景。未自动发现技能的 Agent 可按仓库路径直接加载。

## Impact

涉及 `project-foundation` 的交付、技能管理和评审规范。以 `wardrobe-user-guide` 的离线教程要求为验收依据。教程入口为 `docs/用户教程.md` 和 Android 应用内离线教程，截图资源随对应章节更新。
