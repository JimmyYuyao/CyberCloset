# 衣柜 App

基于 Kuikly 和 Kotlin Multiplatform 的衣柜应用。当前基础版本包含 Android 宿主和共享模块，启动后显示「我的衣柜」。业务功能从首个经人工审核的 OpenSpec 变更开始开发。

## 开发环境

| 工具 | 版本与用途 |
| --- | --- |
| Git | 本地版本管理，默认分支 `main` |
| JDK | 17 |
| Android SDK | Android 14（API 34）及 Build Tools 34.0.0，集成测试使用 API 23 及以上的设备或模拟器 |
| Gradle Wrapper | 8.9，首次运行自动下载并校验 |
| Kotlin 与 Kuikly | Kotlin 2.1.21，Kuikly `2.7.0-2.1.21` |
| Node.js 与 OpenSpec | Node.js 22.20.0 或更新版本，OpenSpec 2.2.0 |

从仓库根目录运行以下命令。通过 Android Studio 安装 SDK，也可用 `ANDROID_HOME` 指向现有 SDK。将 `JAVA_HOME` 指向 JDK 17。

```powershell
npm install -g @fission-ai/openspec@2.2.0
openspec --version
git config --local core.hooksPath .githooks
openspec schema validate wardrobe-workflow
openspec validate --all --strict
```

全新克隆后执行一次 `git config --local core.hooksPath .githooks`，使 Git 加载版本库里的提交检查。当前工作区可通过 `.\.local-tools\openspec\openspec.exe` 调用已下载的 OpenSpec。

## 构建和测试

```powershell
.\gradlew.bat :shared:testDebugUnitTest
.\gradlew.bat :androidApp:assembleDebug
adb devices -l
node scripts/android-smoke.mjs emulator-5554
node --test scripts/workflow.test.mjs
node --test scripts/workflow.integration.test.mjs
```

在 macOS 和 Linux 上将 `.\gradlew.bat` 改为 `./gradlew`。集成测试会在指定设备安装调试 APK，启动应用并验证 Kuikly 渲染的「我的衣柜」。运行前启动并解锁设备，将示例序列号替换为 `adb devices -l` 列出的实际值。将 Android SDK 的 `platform-tools` 加入 `PATH`，或设置 `ANDROID_HOME`。

当前目录 `F:\衣柜app` 含中文。若 Windows 上的 Gradle 单元测试进程报 `ClassNotFoundException`，可以映射空闲盘符后从根目录重跑。在当前工作区已验证以下方式。

```powershell
subst W: "F:\衣柜app"
Push-Location W:\
try {
    .\gradlew.bat :shared:testDebugUnitTest
    if ($LASTEXITCODE -ne 0) { throw '单元测试失败' }
    .\gradlew.bat :androidApp:assembleDebug
    if ($LASTEXITCODE -ne 0) { throw '构建失败' }
} finally {
    Pop-Location
    subst W: /d
}
```

测试报告位于 `shared/build/reports/tests/testDebugUnitTest/index.html`。调试 APK 位于 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。Android Studio 可从同一目录打开项目并运行 `androidApp`。

## 日常开发

创建需求 → 人工审核 → 制定计划 → 执行计划 → 单元测试 → 集成测试 → 审核代码 → 完成提交。

从[开发流程与规格规范](docs/开发流程.md)开始。新增功能用 `feat/<变更ID>`，修复用 `fix/<变更ID>`，纯维护用 `chore/<变更ID>`。各 Agent 共用 [AGENTS.md](AGENTS.md)、[正式规格](openspec/specs/project-foundation/spec.md)与[项目记忆](docs/项目记忆/README.md)。当前交付落在本地 Git，可用 `git remote -v` 查看已配置的远程地址。

- `shared/` 共享 Kuikly 页面与逻辑。
- `androidApp/` Android 宿主与平台接入。
- `openspec/changes/` 存放进行中的提案。完成后把原始 `proposal.md` 和审核、实施、决策、错误、测试和代码评审统一归档到 `openspec/changes/archive/` 并提交到 Git。
- `openspec/schemas/wardrobe-workflow/` 项目流程和中文产物模板。

[Kuikly 官方快速开始](https://github.com/Tencent-TDS/KuiklyUI/blob/main/docs/QuickStart/common.md) · [OpenSpec 官方文档](https://openspec.dev/docs/)
