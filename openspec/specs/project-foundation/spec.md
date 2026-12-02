# 项目基础设施

## Purpose

为衣柜应用提供 Kuikly 工程入口、可复现的测试方式和本地开发流程。开发者可以构建调试应用、在 Android 上验证渲染，并通过 OpenSpec 追溯变更从需求审核到 Git 提交的记录。

## Requirements

### Requirement: Android 宿主渲染 Kuikly 入口页

Android 调试应用启动后必须（MUST）由 Kuikly 渲染共享模块的入口页面。

#### Scenario: 首次启动应用

- **GIVEN** 已安装衣柜调试应用的 Android 设备或模拟器
- **WHEN** 启动衣柜应用
- **THEN** 界面显示「我的衣柜」

### Requirement: 变更按审核顺序交付

功能变更必须（MUST）记录提案和可验证场景，取得人工需求审核，再制定计划、实施、运行单元测试、运行集成测试、审核代码并归档提交。

#### Scenario: 未获得人工批准

- **WHEN** 提案和增量规格写完但相应版本尚未获批
- **THEN** 停在人工审核阶段

#### Scenario: 准备提交已实施的变更

- **GIVEN** 审核记录对应当前需求，实施任务已完成，两类测试都通过，代码评审结论为通过
- **WHEN** OpenSpec 严格验证通过并归档变更
- **THEN** 将代码、规格与归档记录一同纳入本地 Git 提交
