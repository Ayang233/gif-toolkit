1.19 主要改动

升级
- Miuix 基线升到 11f6898c（v0.9.5-rc06 + 48 个提交，73 个提交）。Gradle 9.9.4、activity-compose 1.13.1；Kotlin 2.5.0、Compose Multiplatform 1.13.0、AGP 9.5.3 不变。

调整（自造实现换成官方能力）
- 底栏胶囊按官方示例限宽（3 个 tab 上限 262dp，不再铺满整行）。
- 关于页图标盒与标题模糊形状改用平滑圆角（squircleSurface / rememberSquircleShape），四角与卡片一致。
- 主操作按钮的进度填充动画、主题切换的逐色过渡改用官方 GlassMotion 曲线。
- 素材行的「清除」图标改吃 Icon 默认 24dp；卡片外边距、说明段落内边距改取官方 token。
- 底部系统安全区补上 displayCutout。

说明
- 上游把浮动玻璃栏的底部留白改成按屏幕圆角推导；通栏主操作条公式与页面配色层次不变。
- 功能、设置项、版式比例没有变化。逐项差异见 docs/miuix-baseline-02da3840-to-11f6898c-diff.md。
