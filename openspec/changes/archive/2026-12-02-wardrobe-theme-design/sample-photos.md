# 二十件样衣来源与雷电实测

从 Pexels 下载 20 张不同照片作为本次本地验收样衣。包含上衣、外套、裙装、运动鞋、皮鞋、靴、帽和包。原照用于本机测试，下载照片和测试导入包归入本地测试目录。新增档案带 `QA`，备注记录原始来源编号，可在当前雷电实例搜索查看。原有用户档案保留。 [Pexels 图片许可](https://www.pexels.com/license/)

| 样衣 | 照片来源 |
| --- | --- |
| 米白扣领衬衣 | [Pexels 11674381](https://www.pexels.com/photo/a-hand-holding-a-hanger-with-white-polo-long-sleeves-11674381/) |
| 麂皮休闲鞋 | [Pexels 4219177](https://www.pexels.com/photo/trendy-suede-sneakers-placed-on-white-windowsill-4219177/) |
| 复古红丝绒裙 | [Pexels 6801443](https://www.pexels.com/photo/a-single-red-velvet-dress-hanging-on-a-clothing-rack-6801443/) |
| 奶油色套头针织 | [Pexels 13918752](https://www.pexels.com/photo/a-cream-sweater-hanging-on-a-clothes-hanger-13918752/) |
| 棕色宽檐帽 | [Pexels 17068555](https://www.pexels.com/photo/close-up-of-a-brown-hat-lying-on-beige-fabric-17068555/) |
| 烟灰上衣 | [Pexels 13094233](https://www.pexels.com/photo/gray-shirt-hanging-on-a-clothes-hanger-13094233/) |
| 黑色皮革及踝靴 | [Pexels 32498579](https://www.pexels.com/photo/stylish-black-leather-ankle-boots-on-wooden-floor-32498579/) |
| 焦糖色皮包 | [Pexels 35324419](https://www.pexels.com/photo/elegant-brown-leather-purse-on-display-35324419/) |
| 莓红针织开衫 | [Pexels 36129313](https://www.pexels.com/photo/bright-red-knit-cardigan-on-hanger-display-36129313/) |
| 小黑裙 | [Pexels 19895958](https://www.pexels.com/photo/black-dress-on-a-hanger-19895958/) |
| 白色系带运动鞋 | [Pexels 21419626](https://www.pexels.com/photo/pair-of-white-sports-shoes-21419626/) |
| 浅粉上衣 | [Pexels 20184269](https://www.pexels.com/photo/pink-clothes-on-hanger-20184269/) |
| 叠穿外套 | [Pexels 5424909](https://www.pexels.com/photo/shirt-and-coat-on-cloth-hanger-5424909/) |
| 遮阳帽 | [Pexels 7816593](https://www.pexels.com/photo/close-up-shot-of-a-person-wearing-a-sun-hat-7816593/) |
| 日常套头毛衣 | [Pexels 12944791](https://www.pexels.com/photo/sweater-on-a-hanger-12944791/) |
| 垂坠感连身裙 | [Pexels 18367998](https://www.pexels.com/photo/dress-on-hanger-on-wardrobe-18367998/) |
| 黑色漆皮鞋 | [Pexels 2112753](https://www.pexels.com/photo/pair-of-black-patent-leather-shoes-2112753/) |
| 棕色随身小包 | [Pexels 28310312](https://www.pexels.com/photo/a-brown-purse-sitting-on-top-of-a-table-with-a-camera-28310312/) |
| 黑皮靴 | [Pexels 7707102](https://www.pexels.com/photo/a-person-wearing-black-leather-boots-7707102/) |
| 帘边复古裙 | [Pexels 27631694](https://www.pexels.com/photo/a-black-and-white-photo-of-a-dress-hanging-on-a-curtain-27631694/) |

## 雷电实测

测试使用雷电 9 的 Android 9 实例，屏幕为 900×1600。Android 装置测试调用现有导入及 Room 存储，确认 20 张照片各生成独立封面。

| 当次已安装版本 | 列数 | 首行照片宽度 | 滚动可见数量 |
| --- | --- | --- | --- |
| 原先 320dpi，约 450dp 宽 | 2 | 406px | 20 |
| 临时设为 212dpi，约 679dp 宽 | 3 | 275px | 20 |

按英文 `QA` 搜索，逐段滚动核对实际出现的 20 张封面。进入「米白扣领衬衣」详情验证关联照片。原屏幕密度和搜索结果已恢复。宽视口截图随密度改变，保留为当前版本的基线对照。常见手机宽度下的新三列规则、字号与组件仍由后续实现和验收覆盖。

实拍文件保存在本地测试目录 `.local-tools/wardrobe-theme-test/`，包括 `device-two-columns.png`、`device-three-columns-wide.png` 和 `device-sample-detail.png`。
