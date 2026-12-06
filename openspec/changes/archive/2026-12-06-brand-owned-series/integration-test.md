# 雷电集成测试

结果 = 通过
命令 = adb install -r、adb shell am instrument -w com.wardrobe.app.test/androidx.test.runner.AndroidJUnitRunner、雷电界面验收、node scripts/check-apk-update.mjs、node --test scripts/workflow.integration.test.mjs
环境 = 雷电 Android 9（API 28），emulator-5554，CyberCloset 0.2.1 覆盖更新至 0.2.2。
证据 = 雷电界面实测管理、录入和组合筛选。Android 装置测试 6 项、Git 归档集成测试 1 项通过。内置教程九张截图与 APK 资源一致。

| 场景 | 实际结果 |
| --- | --- |
| 覆盖升级 | APK 签名与包名一致，内部版本 5 → 6。旧测试衣物仍关联优衣库 AIRism，五张照片可访问。 |
| 自定义分组 | 直接从耐克与优衣库分组各新增一个 Commute。搜索 Commute 时两条结果仍缩进显示在各自品牌下。点优衣库系列标签能进入编辑并显示所属品牌。 |
| 引用保护 | 在雷电确认删除一个已被衣物使用的系列，应用提示先调整衣物关联。Room 用例另验证同品牌重名拦截、不同品牌同名、编辑保留关联和删除未引用系列。 |
| 录入 | 给一件测试衣物先选优衣库，再选它的 Commute；另一件测试衣物只选耐克，系列留空。保存后两件均能查看。 |
| 组合筛选 | 选整个耐克、优衣库下的 Commute，并叠加「衬衣」。查到两件对应测试衣物，耐克未填系列可匹配，优衣库 AIRism 被排除。 |
| 新库与备份 | Room 用例确认初始化仅含预置品牌；五图备份恢复、自定义系列关联及旧结构迁移用例均通过。 |
| 中文教程 | 安装最终 APK 后，从雷电设置进入「使用教程」，打开品牌章节和截图图注。品牌管理、录入、筛选截图已更新。 |
