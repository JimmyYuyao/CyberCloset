# 变更提案：锁定一件，帮我搭

变更类型 = feat

目标版本 = 0.8.0

## Why

衣柜已经记录了单品的种类、颜色、主风格和实际穿着，也能从一件衣物查找旧套装。选定今天想穿的一件衣物后，仍需要逐件筛选其余单品。遇到旧搭配不合适、只有一件想保留，或者希望换个穿法时，用户要反复在档案和套装之间切换。把推荐和单件替换集中在同一页，可以用现有的衣柜照片和历史记录完成这项日常任务。

## What Changes

- 从单品详情点「帮我搭」，以该衣物为固定起点，最多展示三套组合。每套用现有封面组成搭配预览，并用实际颜色、风格或穿着记录说明排序依据。
- 优先提供穿过的搭配和新组合。独立提供一套含少穿单品的组合，候选不足时显示实际数量。位置冲突、同件衣物重复和已删除衣物在排序前过滤。
- 支持锁定多个额外位置、解锁额外位置、搜索同位置候选和确认替换。锁定应用到当前草稿和之后选择的推荐，替换只写当前草稿的目标位置。
- 使用现有套装编辑和穿搭日历入口承接确认。预填成员，再选择存为套装、加入日历计划或记为实际穿着。
- 在手机本地读取衣柜档案和实际穿着记录并排序。预览直接使用本地封面或占位图，完整操作可在飞行模式下完成。

## Impact

- 新增 `outfit-suggestions` 能力。复用 `garment-catalog`、`garment-media`、`wardrobe-groups` 和 `wardrobe-wear-calendar` 的档案、封面、套装位置与历史语义。
- Android 首版以现有 Kuikly 简洁主题呈现。推荐和试选属于当前页面草稿。持久保存的对象沿用套装、计划与实际穿着三种记录。
- 实施时同步更新 `README.md`、`docs/用户教程.md` 和应用内离线教程。用雷电 `test` 的交付版界面配图，包含入口、额外锁定、单件替换、候选不足和保存去向。

## 审阅原型

![左图是从针织衫开始的三种搭配推荐，右图是保留针织衫与白鞋后选择替换下装](assets/recommend-and-replace.webp)

1. 打开[可点击界面原型](interaction-preview.html)，在针织衫详情点「帮我搭」。
2. 锁定白色运动鞋，选择「试试新搭法」。检查针织衫和鞋是否保留。
3. 点下装的「换一件」，搜索「裙」，选中半裙并确认。检查当前搭配是否只改了下装。
4. 点「完成搭配」，查看套装、日历计划和记穿的确认入口。

照片是本地演示样衣，原型使用示例穿着记录，确认动作只演示流程。审阅「穿过的搭配」时，可以对照[离线搭配推荐规格](specs/outfit-suggestions/spec.md)核算日期、锁定和排序规则。

样衣来自公开演示与素材库，为原型裁切为本地缩略图。[针织衫](https://www.pexels.com/photo/a-cream-sweater-hanging-on-a-clothes-hanger-13918752/) · [黑裤](https://www.pexels.com/photo/black-trousers-and-transparent-dress-on-hanger-placed-on-chandelier-6046220/) · [牛仔裤](https://www.pexels.com/photo/set-of-clothes-on-white-fabric-14577586/) · [运动鞋](https://www.pexels.com/photo/pair-of-white-sports-shoes-21419626/) · [短靴](https://www.pexels.com/photo/stylish-black-leather-ankle-boots-on-wooden-floor-32498579/) · [短裙](https://huggingface.co/spaces/fashn-ai/fashn-vton-1.5/blob/main/assets/examples/garment5.jpeg)
