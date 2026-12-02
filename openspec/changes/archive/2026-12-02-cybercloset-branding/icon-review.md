# CyberCloset 图标设计审阅

## 设计依据

产品是记录衣物、照片和穿着次数的个人衣柜。图标在设置五套外观的同时保持一套品牌标识，应用名称由系统显示。按 [Design App Icons](https://github.com/metaforismo/app-icon-design-skill/blob/main/skills/design-app-icons/SKILL.md) 先确定题材和轮廓，再做静态预览与人工选版。实现目标为 Android，后续桌面兼容性依据[Android 自适应图标规范](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive)验收。

查阅 [Whering](https://play.google.com/store/apps/details?id=com.whering.app) 和 [Acloset](https://play.google.com/store/apps/details?id=com.looko.acloset) 的商店定位，确认同类均以数字衣柜为核心。CyberCloset 使用折叠裁剪或打开柜门表达实体衣物归档，避开首轮较常见的线框衣架。

## 当前审核稿 · A4 浅紫衣柜

在 A3 的浅丁香紫配色上加入打开的双柜门、柜体和挂杆，让连衣裙位于柜内。柜体和门板使用冷色，保留连衣裙的奶油白领口、收腰和暖色宽裙摆。

[桌面静态预览](assets/concept-a4-preview.png)检查了 48 像素圆角、32 像素圆形和 48 像素圆形。32 像素下仍能区分两侧柜门和裙子主体。接入后将在雷电实测实际遮罩。

[A4 原稿](assets/concept-a4.png)为内置 ImageGen 输出的 1254 × 1254 像素不透明 PNG，SHA-256 为 `4771c39cb8a34cbbbc6aa9251a9ad99a09c10fd5dcde82c7031e738f470311a3`。当前待审核。

### A4 提示词

```text
Use case: precise-object-edit, logo-brand.
Asset: one complete, square, full-bleed Android launcher icon for CyberCloset. Image 1 is the current A3 master and the edit target. Keep the recognizable cream-top, warm-apricot and dusty-rose A-line dress with short cap sleeves, nipped waist, and full wavy skirt, viewed straight from the front. Keep its cloth finish and palette almost exactly the same. Slightly reduce the dress to approximately 45–49% of the square height to make room for the whole wardrobe, keeping it the hero.
Turn its plain lilac field into a bright, thoughtfully designed OPEN WARDROBE scene. Behind the dress there is a clearly legible compact wardrobe carcass, a rounded rectangular cabinet opening with a slightly shaded light lavender back wall, one visible simple hanging rail just above the dress, and two symmetrical cabinet doors swung out to the viewer's left and right like shallow wings. Each open door is a broad pale lavender-blue piece of cabinet wood with ONE large inset panel and a clean subtle darker lilac edge, a literal piece of furniture, minimal yet immediately legible. The back and doors create one unified emblem that encloses the dress, from just above its shoulders down to just beneath its hem. Use a light lilac field #B9AFE2 edge to edge and a medium pastel-lilac cabinet interior #9F8CCA, with paler cabinet doors #DDD0F4 and selective muted-violet edges; include separation of the large door planes at 32px, avoiding faint hairlines. Dress stays the warm focal shape, visually layered in front of the wardrobe interior; cabinet stays cool. Premium fashion-editorial paper relief, tactile matte cabinet wood and fabric, discreet dimensionality. Center all meaningful details optically within about 62% of square width and height. Subject must remain recognizable under a circular mask and be composed as a single readable icon at 32px. No dark corners or wine background, no room outside the cabinet, no shelves, drawers, extra clothes, ornaments, ornate hardware, border around the tile, pre-rounded canvas corners, labels, logos, letters, mockups, or watermarks. Output the one square icon graphic only.
```

## 历史稿 · A3 浅丁香紫

[A3 原稿](assets/concept-a3.png)在 A2 基础上将酒红背景换成浅丁香紫，[静态预览](assets/concept-a3-preview.png)检查了两种遮罩。内置 ImageGen 生成的 PNG 为 1254 × 1254 像素，SHA-256 为 `bce4de473528b371f2e356930a2bc87f5bda04be14493099f31f6c5a264577ba`。

### A3 提示词

```text
Use case: precise-object-edit and logo-brand.
Edit target: Image 1, the CyberCloset A2 square app launcher artwork. Replace the backdrop ONLY. Give the whole tile a clearly light spring lilac field, an elegant fresh pastel purple close to #B6A8DE, uniformly bright to all four edges, with only the faintest tonal lift toward the corners if any. Keep it distinctly lavender, neither white nor washed-out gray, and never dark or wine. The fully opaque light lilac field needs enough saturation and contrast directly behind the ivory neckline and pink hem to keep the dress's shape distinct at 32 px.
Strict invariants: preserve the same intact A-line dress, same centered scale, silhouette, sleeve curves, shallow wide neckline, cream upper fabric, peach-to-rose overlapping skirt planes, waist, wavy hem, subtle fabric sheen, framing, and overall crop from Image 1. Keep the dress region as close to the original pixels as possible. The only visible design change must be the background. No dark vignette or dark edge, no shadow around the garment, no trim, no frame, no pre-rounded corners, no text, no additions or props. Output a single square edge-to-edge, opaque app icon art.
```

## 历史稿 · A2 女士连衣裙

用户要求用女士衣物代替西装。保留 A1 的深酒红背景、奶油白与暖杏配色及轻微布料质感，主体改为正面短袖、收腰、宽裙摆的连衣裙。裙摆用暖杏和玫瑰粉的大色块表现褶量。原稿为 1254 × 1254 像素的不透明 PNG，使用内置 ImageGen 参考 A1 重绘。

通过[静态预览](assets/concept-a2-preview.png)核对圆角 48 像素、圆形 32 像素和 32 像素灰度构图。短袖、收腰和宽裙摆在三种预览下仍可辨。

[A2 原稿](assets/concept-a2.png)的 SHA-256 为 `6a8927e03df81f049da89ea968027c0553d55bc59af7c2c5ab209e79be17d4c1`。

### A2 提示词

```text
Use case: logo-brand.
Asset type: one revised, original, full-bleed square Android launcher icon for CyberCloset, a personal fashion wardrobe app.
Image 1 is the earlier A1 icon and is a style reference and edit target. Keep its beautiful deep wine-burgundy continuous opaque square background, centered single-object editorial composition, warm creamy ivory and soft apricot color harmony, and restrained satin-paper relief. Completely replace the folded blazer with one elegant distinctly feminine knee-length A-line dress, viewed frontally. This is a single finished dress with a broad rounded bateau neckline, two small short cap sleeves, a clearly inward-curving fitted waist, and a dramatic wide flared skirt with generous rounded hem. The skirt silhouette is the primary recognition anchor. The bodice is luminous warm ivory (#FFF1D8); the full skirt is a richer soft peach / muted dusty rose (#E49687 to #C76477), with two broad simple color planes evoking fabric folds and an ivory highlight kept inside the garment. Use a minimal visible waist transition, no separate belt or separate objects. Style is modern fashion editorial and sophisticated boutique stationery, simple and irresistibly recognizable at 32 pixels. Render broad decisive shapes and clean edges. Keep all meaningful subject within the central 57% of square width and height, with even breathing space and optical centering. Marginal background should remain the same deep solid wine color around the silhouette. No hangers, no humanoid, no mannequin, no text, no initials, no lapels, no jacket, no buttons, no lace, no bows, no decoration, no outer frame, no baked rounded corners, no device mockup, no watermark. Output the complete single square icon concept only.
```

## 上一轮候选

| 版本 | 识别点 | 小尺寸观察 | 审核状态 |
| --- | --- | --- | --- |
| [A1 折叠西装](assets/concept-a1.png) | 酒红色折叠西装、奶油白和杏色构成的大翻领 | 32 像素下翻领和开口明显，灰度下仍有外轮廓。偏时装品牌，单靠图标未必联想到衣柜收纳 | 由 A2 取代 |
| [B1 打开的衣柜](assets/concept-b1.png) | 橄榄灰柜体、赤陶色柜门和柜内短袖 | 32 像素下短袖仍清楚，柜框在暗底上显得更轻。对衣柜用途的表达更直观 | 历史稿 |

上一轮比较中，A1 的双翻领在小尺寸下更抢眼。两款已用 [对比图](assets/concept-comparison.png) 检查 48 像素圆角、32 像素圆形和 32 像素灰度。

## 生成记录

两幅原稿都用内置 ImageGen 单独绘制。均为 1254 × 1254 像素、全不透明的 PNG。

| 版本 | SHA-256 |
| --- | --- |
| A1 | `f2326d15d074291ca0236e13f5fe8d7903d334f3c88196c049de09aca433b4b5` |
| B1 | `e962560719a24f0632ec7c3f3428c87be2357216e6d02f24d6d02f1e2100e37d` |

### A1 提示词

```text
Use case: logo-brand.
Asset type: one new full-bleed square Android launcher icon for CyberCloset, a fashion wardrobe organizer. Original design, no reference artwork.
Direction A1, folded tailoring. Create a one-glance symbol of one neatly folded tailored blazer seen exactly from the front, its compact nearly square body capped by broad sculptural shoulders, bottom left just slightly turned up like a folded page. The defining visual is a dramatic V collar: two generously thick, clean lapel masses, crossing subtly low, and an open upright negative space between them gives immediate clothing recognition. Make one left lapel soft ivory, the other a restrained warm apricot, on a deep red wine body. Use just one bold notch per lapel. The body is neatly edited with broad curves and decisive clean cuts, like a tiny luxury fashion editorial illustration. Avoid loose sleeves, buttons, pockets, stitches, labels, hanger, border and circles. Color relationship: solid deep mulberry full-bleed background #341526; body richer raspberry wine #9F3D51; the high-contrast collar in warm ivory #FFF1D8 and warm peach #E89A78. Allow a tiny amount of restrained tonal shading inside each material plane for sophisticated editorial quality, never glossy or noisy. Single compact focal silhouette, visually centered, confined to central 59 percent width and height with generous even outer space. The image must be beautiful and unmistakable even at 32 px. Exact square, opaque edge-to-edge, straight-on, one icon only, no typography, no monograms, logos, generic sparkles, watermarks, device mockup, presentation card, or pre-masked outer corners.
```

### B1 提示词

```text
Use case: logo-brand.
Asset type: one new full-bleed square Android launcher icon for CyberCloset, a fashion wardrobe organizer. Original design, no reference artwork.
Direction B1, the open wardrobe. One compact modern wardrobe with one open hinged door, drawn as a sophisticated poster-like emblem. The signature silhouette is three generous planes: a harmonious sage rectangular cabinet outer frame, one apricot door swung open to the right as a single bold trapezoid, and inside the shadowy wardrobe opening a bright cream hanging short-sleeve shirt silhouette in simple negative space, like a reveal when you open a cabinet. Make the garment immediately identifiable by both short sleeves and its small scoop neckline. Keep the silhouette deliberately simple, rounded at broad furniture corners only. The wardrobe door has no handle, decoration or panel lines; no feet, shelves, drawers, frame outline, or hanger drawing. Subtle two-tone dimensionality like cut paper, with strong luminous forms on a solid charcoal olive background #22291E, olive-sage #9DAE77 furniture, cream #FFF1D7 garment, and muted terracotta #CE7955 open door. Distinct editorial finish, controlled figure-ground, no gradients on the dark canvas, no extra props. Center the entire scene optically with all meaningful artwork in the central 59 percent square, leave real breathing room; contrast survives grayscale and 32 px. Exact square with opaque edge-to-edge background and plain unmasked corners. Single icon only, no text, initials, logos, mockup, watermark, shine, sparkles, or outer decoration.
```
