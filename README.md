# CyberCloset

CyberCloset 是基于 Kuikly 和 Kotlin Multiplatform 的个人衣柜应用。Android 首版将衣服、鞋履、帽饰和配饰保存在本机，可以按照片和条件找回想要的单品。

## 功能

- **衣物档案**。新增、查看、修改和删除。支持名称、细分类别、尺码、穿着次数、年月日、全款或定金加尾款、照片颜色、一至五星喜爱程度及备注。
- **单件衣物相册**。每件最多五张，可在 App 内拍照、从系统相册选择、替换指定照片、移除、设置封面。本地封面颜色可手动修正。
- **查询与种类**。名称模糊匹配，可组合衣物种类、日期、总价和颜色筛选。种类直接选择「衬衣」「短裙」等，可添加、修改和删除。
- **品牌分类**。在每个品牌下自定义分类，按名称、拼音或首字母查找，可筛选整个品牌或它的某些分类。
- **四级分组与套装**。同一衣物可直接加入任意层级的多个节点。上级显示去重后的本组和后代成员，套装保留搭配位置。
- **筛选与排序**。按多个分组及其后代组合筛选。支持更新时间、购入日期、购入价格、穿着次数、系列、分组路径和单次穿着成本双向排序。
- **购入统计**。支持全衣柜、分组及其后代、手选衣物。重复衣物只计一次，待补录尾款及无价格的档案单独标明。
- **衣柜统计**。用环形图查看品牌、主风格、种类、购入价格和穿着次数，逐级对比分组。可以从图例查看衣物明细，也能批量标注主风格。
- **单次穿着成本**。在衣物详情按购入总价和穿着次数计算，精确到分。
- **穿搭日历**。从日历、单件或套装记穿，支持补记、安排计划和撤销。实际穿着按衣物和日期去重，升级时保留旧累计。
- **搭配复用**。在单件衣物下查看当前套装与曾经穿过的搭配，从已穿记录直接用原成员开始新的记穿或计划。
- **帮我搭**。从单件衣物发起离线搭配，按实穿记录、颜色、主风格和喜爱程度找组合。锁住想保留的单品，可以只替换一个位置，再保存套装或记穿。
- **换机与教程**。在设置中导出完整备份并在另一台设备恢复。打开「设置 → 使用教程」可离线读图文步骤。[CyberCloset 0.8.0 用户手册](docs/用户教程.md)
- **五套主题**。简洁、可爱、华丽欧式、动漫、哥特，能在设置中预览和切换。

首版资料保存在 `wardrobe-catalog` 归档中。[需求提案及四份验收规格](openspec/changes/archive/2026-12-02-wardrobe-catalog/proposal.md) · [软件架构设计](openspec/changes/archive/2026-12-02-wardrobe-catalog/system-design-review.md) · [界面设计](openspec/changes/archive/2026-12-02-wardrobe-catalog/ui-design-review.md)

新版包含照片网格、空衣柜引导及更清晰的底部操作。[新版界面设计与原始素材](openspec/changes/archive/2026-12-02-wardrobe-visual-redesign/ui-design-review.md) · [雷电验收记录](openspec/changes/archive/2026-12-02-wardrobe-visual-redesign/integration-test.md)

## 开始使用

1. 空衣柜请选择「添加第一件衣物」。录入后从照片网格浏览档案，继续录入可点底栏上方的「＋ 添加衣物」。常规手机默认三列，可在衣物件数旁切换两列。窄屏和放大系统文字时界面会临时减列。名称和种类是必填项，其他字段可随时补录。
2. 从衣柜打开衣物详情，左右滑动顶部照片或点箭头即可逐张查看，点照片看大图。「管理相册」可以添加、替换、移除和设置封面。满五张仍可替换，回到详情时继续查看原照片或相邻照片。
3. 首页名称搜索和筛选可组合使用。打开「筛选」，多选种类，进入品牌列表整选或在专页细选，并设置日期、总价和颜色，点「应用筛选」才更新列表。「重置筛选」只清除当前草稿，首页的「清除筛选」保留名称搜索。尾款待补录的衣物没有可筛选总价。
4. 从「分类 → 衣物种类」添加种类，也可从筛选的「编辑种类」打开同一资料。改名保留已选项，删除成功后清除对应筛选条件。删除已被衣物引用的种类时先选接收种类。
5. 在「设置 → 界面风格」使用同一组封面对照字形、纹样和标签，再应用喜欢的主题。档案及照片保存在本机应用数据中，卸载时系统会移除这些数据。
6. 衣物尺码可在录入或编辑时填写，例如 `M`、`38` 或 `165/84A`。详情的穿着次数从零开始，可点「＋1」「−1」，或用「输入次数」直接设置。
7. 从「分类 → 品牌分类」打开品牌目录。点品牌名称打开专页，可编辑品牌资料并添加或修改所属分类。筛选的品牌专页也提供「编辑品牌」和「管理分类」。录入时先选品牌，再选品牌分类。已知总价且穿过至少一次时，详情会显示「单次穿着成本」。零元衣物仍可计算，尾款未知或穿着次数为零时会显示原因。
8. 从衣柜点「分组」，在一级至三级普通组中可点「新建子分组」。切换「全部成员」或「仅直接成员」，也可在单件衣物详情中同时设置多个直接所属分组。
9. 从衣柜点「购入统计」。选择分组时覆盖后代成员，同件衣物只计一次。也可点衣柜当前排序，选择字段和方向后应用。
10. 在衣柜打开「穿搭日历」，或在套装详情点「记穿」。选择当天穿过的衣物并确认，保存后可撤销。[穿搭日历的图文步骤](docs/用户教程.md#穿搭日历)
11. 在衣物详情点「搭过哪些」，打开当前套装或一条已穿记录。在已穿详情点「再记一次」，核对预选衣物和日期后保存。[从单件找搭配的图文步骤](docs/用户教程.md#从单件找搭配)
12. 从衣柜点「衣柜统计」，选择范围、类别和指标。用图例查某个品牌、价格档位或穿着次数档位里的衣物。[衣柜统计的图文步骤](docs/用户教程.md#衣柜统计)
13. 从衣物详情点「帮我搭」。保留固定起点，按需锁定其他单品，或点「换一件」调整一个位置。点「完成搭配」选择后续操作。[帮我搭的图文步骤](docs/用户教程.md#帮我搭)

按实屏图示操作时，可直接打开手册中的[种类与品牌分类](docs/用户教程.md#种类与品牌分类)、[搜索和筛选](docs/用户教程.md#搜索和筛选)、[分组与套装](docs/用户教程.md#分组与套装)或[购入统计](docs/用户教程.md#购入统计)。手机上可从「设置 → 使用教程」打开相同章节。

## 备份与换机

在旧设备打开「设置 → 数据备份与恢复」，点「导出完整备份」并保存 ZIP 文件。保留文件原样并传至新设备，在新设备点「导入备份」，核对时间、来源版本、衣物和照片数量后确认恢复。若目标设备已有衣柜数据，按提示先导出恢复前备份，再确认替换。ZIP 包含衣物和照片，请存放在自己可控制的位置。

## 从 APK 更新

收到新版 CyberCloset APK 后，可以在手机文件管理器中打开，并在系统安装器确认更新。已有「应用更新」入口时，也可以进入「设置 → 应用更新」，选择收到的 APK，核对版本后点「安装更新」。如果 Android 询问来源权限，允许当前来源后继续安装。

Android 会用新版替换旧应用程序。在安装器点「打开」，或从桌面重新进入 CyberCloset，新版会自动读取原有衣物、种类、品牌分类、照片、封面、尺码、穿着次数和界面偏好。看到「更新已完成，衣柜已就绪。」后即可继续使用。若显示「衣柜加载失败」，点击「重新读取衣柜」。如果 APK 包名或签名不匹配，请换用与原安装版本同一来源的更新包。

交付前递增 `androidApp` 的内部版本号，并检查两版 APK 的包名及签名。用同一受控签名构建供原用户升级的 APK，签名材料保存在仓库之外。

```powershell
node scripts/check-apk-update.mjs ./上一版.apk ./新版.apk
```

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
node scripts/android-catalog-smoke.mjs emulator-5554
node scripts/android-catalog-smoke.mjs emulator-5554 --categories-only
node scripts/android-theme-smoke.mjs emulator-5554
.\gradlew.bat :androidApp:connectedDebugAndroidTest
node --test scripts/workflow.test.mjs
node --test scripts/workflow.integration.test.mjs
```

在 macOS 和 Linux 上将 `.\gradlew.bat` 改为 `./gradlew`。第一个 Android 脚本会安装 APK 并验证 Kuikly 首页；第二个在指定模拟器上创建、修改和删除一条测试档案，并验证查询与主题恢复。设备测试覆盖 Room 组合查询、分类迁移和私有照片导入。运行前启动并解锁设备，将示例序列号替换为 `adb devices -l` 列出的实际值。将 Android SDK 的 `platform-tools` 加入 `PATH`，或设置 `ANDROID_HOME`。

在带虚拟后置相机的专用模拟器上，可为第二个脚本追加 `--media`，验证应用内拍照和系统选图入口。脚本会给测试 App 授予相机权限。

使用 `--categories-only` 验证单层种类标签、改名、删除确认及衣物迁移，并检查普通分组的增改删除。脚本使用预置「衬衣」作为迁移目标。

主题实屏测试使用装有 20 件带照片的 QA 样衣的雷电 Android 9 测试实例，核对主题、两列与三列、窄屏和大字号。手动验收的照片来源和用法见[样衣说明](openspec/changes/archive/2026-12-02-wardrobe-theme-design/sample-photos.md)。

当前目录 `F:\衣柜app` 含中文。若 Windows 上的 Gradle 单元测试进程报 `ClassNotFoundException`，可以映射空闲盘符后从根目录重跑。切换到映射盘符后先执行一次 `clean`，避免 KSP 的增量目录缓存混用两种路径。

```powershell
subst W: "F:\衣柜app"
Push-Location W:\
try {
    .\gradlew.bat clean :shared:testDebugUnitTest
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

从[开发流程与规格规范](docs/开发流程.md)开始。新增功能用 `feat/<变更ID>`，修复用 `fix/<变更ID>`，纯维护用 `chore/<变更ID>`。各 Agent 共用 [AGENTS.md](AGENTS.md)、[正式规格](openspec/specs/project-foundation/spec.md)与[项目记忆](docs/项目记忆/README.md)。先在工作分支完成本地提交。需要远程交付时，用 `git remote -v` 检查远程地址，并确认目标分支。

新增或修改用户功能时，同一变更更新本 README 的功能摘要、`docs/` 中受影响的文档和应用内离线教程。提交前按交付版本核对入口、操作步骤和截图。[文档更新与评审流程](docs/开发流程.md#文档更新与评审) · [用户教程](docs/用户教程.md)

写 Markdown 前加载文档技能，设计或评审移动界面前加载移动设计技能。项目所用的技能和配套资料随仓库提供。[项目技能索引](docs/项目技能.md)

- `shared/` 共享 Kuikly 页面与逻辑。
- `androidApp/` Android 宿主与平台接入。
- `openspec/changes/` 存放进行中的提案。完成后把原始 `proposal.md` 和审核、实施、决策、错误、测试和代码评审统一归档到 `openspec/changes/archive/` 并提交到 Git。
- `openspec/schemas/wardrobe-workflow/` 项目流程和中文产物模板。

[Kuikly 官方快速开始](https://github.com/Tencent-TDS/KuiklyUI/blob/main/docs/QuickStart/common.md) · [OpenSpec 官方文档](https://openspec.dev/docs/)
