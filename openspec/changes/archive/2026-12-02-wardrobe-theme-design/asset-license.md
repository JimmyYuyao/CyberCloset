# 外观资源和授权

运行时图案由本变更的 [ImageGen 纹样样张](assets/ornament-studies.png)按五条既有图案区域导出。原始 PNG、对比图与[提示词](image-prompts.md)随提案保留。APK 使用较小的 JPEG 页眉素材与 Kuikly 的边框，哥特拱形只覆盖卡片角部。衣物原图由现有照片管道提供。

| 资源 | 归属与使用方式 |
| --- | --- |
| `serif-medium.ttf`、`serif-heavy.ttf` | Noto Serif SC。导出指定字重和界面标题字符，保留许可并为派生字体改名。 [项目字体目录](https://github.com/google/fonts/tree/main/ofl/notoserifsc) |
| `sans-heavy.ttf` | Noto Sans SC。导出展示字重和界面字符，保留许可并改名。 [项目字体目录](https://github.com/google/fonts/tree/main/ofl/notosanssc) |
| `playful.ttf` | 站酷快乐体。保留界面标题使用的字符并改名。 [项目字体目录](https://github.com/google/fonts/tree/main/ofl/zcoolkuaile) |
| `cormorant.ttf` | Cormorant Garamond。保留拉丁文字、数字及价目符号并改名。 [项目字体目录](https://github.com/google/fonts/tree/main/ofl/cormorantgaramond) |
| `barlow.ttf` | Barlow Condensed Bold。保留拉丁内容及数字并改名。 [项目字体目录](https://github.com/google/fonts/tree/main/ofl/barlowcondensed) |
| `gothic.ttf` | UnifrakturMaguntia Book。保留拉丁展示字符并改名。 [项目字体目录](https://github.com/google/fonts/tree/main/ofl/unifrakturmaguntia) |

六份原字体许可随字体放在 Android 资源目录 `assets/typography/`。Noto 字体以本机已安装的可变字体为转换输入，许可证仍随衍生文件分发。

中文展示字体覆盖 GB2312 一级常用汉字及项目固定文字。价格字族保留拉丁数字与常见币种符号。设备系统仍提供其余字形的回退。

测试使用的 20 张照片及相应衣物只导入测试实例。照片来源、授权和测试方法见[样衣说明](sample-photos.md)。
