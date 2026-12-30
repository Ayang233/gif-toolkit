1.21 主要改动

升级
- Miuix 基线升到 beb68883（v0.9.5-rc08 + 1 个提交，13 个提交）。工具链不变：Kotlin 2.5.0、Compose Multiplatform 1.13.0、AGP 9.5.3、Gradle 9.9.4。

调整（对齐最新基线 / 官方组件 / miuix-skills）
- 主题设置新增「平滑圆角」独立开关，根部下发 LocalSquircleEnabled，与「玻璃材质」分开保存；关闭后卡片、弹层与玻璃表面退回正圆弧。
- ProgressButton 改为外层 squircleSurface 轨道 + 官方 Button（透明底）+ 进度层，按钮语义、点击、波纹、尺寸内边距与内容色全部由官方 Button 负责，不再复刻其内部结构。

说明
- 新基线以玻璃着色器合并优化、玻璃底栏/侧栏徽标保圆、squircle 缓存与文档、玻璃下拉快速连点修复、弹层内容/IME 修复为主，均自动生效，无破坏性 API 变更。
- 功能与版式比例没有变化；主题页多一个外观开关。逐项差异见 docs/miuix-baseline-2cbbe810-to-beb68883-diff.md，七维度扫描见 docs/os4-round14-audit.md。
