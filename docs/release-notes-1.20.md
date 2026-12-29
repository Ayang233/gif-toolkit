1.20 主要改动

升级
- Miuix 基线升到 2cbbe810（v0.9.5-rc07 + 4 个提交，26 个提交）。工具链不变：Kotlin 2.5.0、Compose Multiplatform 1.13.0、AGP 9.5.3、Gradle 9.9.4。

调整（对齐最新基线 / 官方组件）
- 符号图标改名 Album1 → SmartAlbum（上游名称归一化，同一图形）。
- 底栏 / 侧栏的目的地图标改为填充形态 FolderFill / SettingsFill，与官方示例和 miuix-skills 图标规范一致。
- ProgressButton 对齐官方 Button 结构：内容色经 LocalContentColor 下发、补 minWidth 参数、最小尺寸与内边距用 remember 缓存。
- 关于页顶栏标题改用官方 animateFloatAsState(tween(200))（进度 0.45 阈值）；版本号补上官方同款的 0.95 收起缩放。

说明
- 新基线新增 TextFieldPreference（单行），本项目的字幕输入是多行 TextField，不替换。
- GlassBottomSheet 静止头部上下文 / scrim 取 surfaceContainer、玻璃与 squircle 缓存优化、导航中断物理与弹层退场触摸修复均自动生效。
- 功能、设置项、版式比例没有变化。逐项差异见 docs/miuix-baseline-11f6898c-to-2cbbe810-diff.md，七维度扫描见 docs/os4-round13-audit.md。
