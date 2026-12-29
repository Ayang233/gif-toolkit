# OS4 第 13 轮：全项目自造轮子扫描（基线 2cbbe810）

> 审计对象：`src/androidMain/kotlin/com/ayang/giftoolkit` 全部 36 个 `.kt`（UI 相关 15 个逐行过）。
> 参照：`../miuix` @ `2cbbe810`（= `v0.9.5-rc07` + 4，2026-12-29）、官方 `example/shared`、
> `miuix-skills`（`references/{surfaces,layout,groups,preferences,overlays,theme,blur,navigation,optional,verify}.md`）。
> 验证环境：Android 16（API 36）模拟器 1080×2400 @420dpi，GPU 模拟；官方 example APK
> （`top.yukonga.miuix.uitest.debug`）同基线编译并安装对照。

## 0. 结论

项目在上一轮（1.19，`11f6898c`）已经完成大部分「自造 → 官方」替换；本轮在最新基线上重扫 7 个维度，
**没有发现新的手写组件/手写模糊/手写缓动**，剩余的自有代码都属于「库无对应能力」或「官方 example 复刻」。
本轮实际改动 4 处（1 处编译必需 + 3 处对齐官方 example / 官方 Button / miuix-skills 图标规范）：

| # | 维度 | 改动 | 文件 |
| --- | --- | --- | --- |
| 1 | 基线升级 | `MiuixIcons.Symbol.Album1` → `SmartAlbum`（上游 `45e8c6bc` 改名） | `ui/ToolCatalog.kt` |
| 2 | 状态与可访问性 / 组件结构 | `ProgressButton` 对齐官方 `Button`：补 `LocalContentColor`、`minWidth`、remember 化 `rowModifier` | `ui/ProgressButton.kt` |
| 3 | 动效 | 关于页顶栏标题改用官方 `animateFloatAsState(tween(200))`（阈值 0.45），不再线性插值 | `ui/PageChrome.kt` |
| 4 | 动效 / 图标 | 关于页版本号补 0.95 缩放（官方 About 同款）；底栏/侧栏图标改填充形态 `FolderFill` / `SettingsFill` | `screens/AboutScreen.kt`、`App.kt` |

## 1. 组件结构与布局实现

| 检查项 | 现状 | 判定 | 证据 |
| --- | --- | --- | --- |
| 页面骨架 | `Os4ListPage` 组合官方 `Scaffold` + `GlassTopAppBar` + `LazyColumn` + `VerticalScrollBar`；结构（录制层与顶栏兄弟、弹层在录制层外）是 AGENTS 第 1/11 条硬约束所需 | 合规组合（example 级骨架） | `ui/PageChrome.kt:155` |
| 卡片 | `GroupCard` 只套官方 `Card`（加 12dp 外边距 + AMOLED 色）；关于页 / 弹层用官方 `GlassCard` | 合规 | `ui/Widgets.kt:157`、`screens/AboutScreen.kt`、`screens/LibraryScreen.kt:274` |
| 列表项 | 全部用官方行组件：`ArrowPreference`（主页/设置/作品/许可）、`BasicComponent`（选文件/弹层动作）、`SwitchPreference` / `SliderPreference` / `GlassDropdownPreference` / `ColorPalette`；无手写 `Row + clickable + padding` | 合规 | `screens/HomeScreen.kt:41`、`ui/Widgets.kt:263/288/313`、`screens/LibraryScreen.kt:291` |
| 对话框 | 删除确认走官方 `GlassDialog` + `GlassDialogButton`（`Destructive` 角色、12dp 等宽按钮组） | 合规 | `screens/LibraryScreen.kt:119-152` |
| 底部弹层 | 文件操作面板走官方 `GlassBottomSheet` + `GlassCard` + `BasicComponent`，`innerPadding` 消费、`navigationBarsPadding()` + 16dp 收尾 | 合规 | `screens/LibraryScreen.kt:243` |
| Tab 行 | 项目无页内 Tab；主题模式 3 档用官方 `GlassDropdownPreference`（与官方 `ThemeSettingsPage.kt` 一致） | 无自造 | `screens/ThemeScreen.kt:47` |
| 按钮 | 结果卡用官方 `Button`；主操作条按钮 `ProgressButton` 因库无「带进度填充的 Button」而保留自有实现，但结构逐字对齐官方 `Button`（`squircleSurface` + `clickable` + `semantics(Role.Button)`） | 库无能力，保留；本轮补齐与 Button 的差异 | `ui/ProgressButton.kt:62` |
| 顶栏返回键 | 玻璃档 `GlassIconButton` + `ChevronBackward` 28dp；普通档 `IconButton` + `Back` 24dp，RTL 镜像，逐行对齐官方 `BackNavigationIcon.kt` | 合规 | `ui/GlassScope.kt:205-243` |
| 底栏 / 侧栏 | 官方 `GlassNavigationBar`（`capsuleMaxWidth` + `widthIn`）与 `GlassNavigationRail`；底栏在 `Scaffold.bottomBar` 槽位、Rail 叠在内容上 | 合规 | `App.kt:276-405`、`App.kt:461` |
| 关于页头部 | 图标盒 `squircleSurface(Color.White, 24.dp)` + 88dp 图；标题 `textureBlur` 采样渐变；`GlassCard` 列表；对齐官方 `AboutPage.kt` | 合规（example 复刻） | `screens/AboutScreen.kt:226-301` |

## 2. 尺寸与间距

| 位置 | 取值 | 官方来源 / 对照 | 判定 |
| --- | --- | --- | --- |
| 卡片水平外边距 / 组间距 | 12dp | 官方 example `padding(horizontal = 12.dp).padding(bottom = 12.dp)`；取 `GlassTopAppBarDefaults.HorizontalPadding` | 对齐 |
| 卡片圆角 | `CardDefaults.CornerRadius`（16dp） | `Card.kt` | 对齐 |
| 卡片内边距（整块内容） | `PaddingValues(16.dp)` | 官方 `CardSection.kt` / `ColorPickerSection.kt` | 对齐 |
| 行高 / 行内边距 / 图文间距 | 56dp / 16dp / 8dp | `BasicComponent` / Preference 默认值，调用点不覆盖 | 对齐 |
| 分组标题 | `SmallTitle`（`subtitle`，28/8dp） | `SmallTitleDefaults.InsideMargin` | 对齐 |
| 说明段落 | `SmallTitleDefaults.InsideMargin` + `footnote1` | 与分组标题同左边线（12+16=28dp） | 对齐 |
| 输入框 | 独立卡片，水平 12dp + 底部 12dp；内部 16dp 吃 `TextFieldDefaults.InsideMargin` | 官方 `TextFieldSection.kt` | 对齐 |
| 底部弹层 | 内容吃 `innerPadding` + `navigationBarsPadding()` + 16dp | 官方 `GlassBottomSheetDemo.kt` | 对齐 |
| 对话框按钮 | 等宽 + 12dp 间距 | `GlassDialogDemo.kt` | 对齐 |
| 主操作条 | 左右 24dp、顶 20dp、底 `max(24dp, 系统底部安全区 + 8dp)` | 官方 `GlassPage.kt` bottomBar 口径；通栏条无库组件 | 合规 |
| 浮动底栏 | 横向 24dp；胶囊上限 `GlassNavigationBarDefaults.maxWidth(itemCount)`（3 项 262dp） | 官方 `GlassPage.kt` | 对齐 |
| 图标尺寸 | 行 24dp / 顶栏动作 28dp / 空态 44dp / 媒体占位 24dp | 符号图标默认 24dp；官方顶栏 28dp；`IconButton` 最小 40dp 由库保证 | 合规 |
| 底部安全区 | `navigationBars ∪ displayCutout ∪ captionBar` 取大 | 与库内部 `rememberNavigationBarBottomInset()` 同源 | 合规（库内部 API 不公开，无法直接 import） |

## 3. 圆角与形状

- 全项目代码里 **没有** 手写 `clip(RoundedCornerShape(...))` / `CircleShape` / `background(shape)`：
  - 预览舞台 / 动画预览：`squircleSurface(color = pageColor(), cornerRadius = CardDefaults.CornerRadius)`
    （`ui/Widgets.kt:386`、`screens/ToolScreen.kt:456`）；
  - 关于页图标盒：`squircleSurface(Color.White, cornerRadius = 24.dp)`（`screens/AboutScreen.kt:246`）；
  - 关于页标题 `textureBlur` 形状：`rememberSquircleShape(remember { GlassShape(16.dp) })`
    （`screens/AboutScreen.kt:147`），等价官方 `rememberSurfaceShape(16.dp)`；
  - `ProgressButton`：`squircleSurface`（`ui/ProgressButton.kt:96`）。
- 对话框 / 底部弹层 / 顶栏 / 底栏 / Rail / 下拉浮层全部由 `miuix-glass` 的 `GlassShape` 路径解析，
  调用点不传 shape。
- 结论：普通圆角与 squircle 的选用正确，对话框与底部弹层走 squircle 路径。

## 4. 字阶与排版

- 除关于页标题外，所有文本均取自 `MiuixTheme.textStyles`（`body1` / `body2` / `button` / `footnote1` /
  `headline1` / `subtitle`，后者由 `SmallTitle` / `BasicComponent` 内部取）。
- 关于页标题 `fontSize = 35.sp` + `FontWeight.Bold` 与官方 `AboutPage.kt:288-289` 逐参一致（官方 example
  本身就没有对应的 textStyle，属 example 口径）；版本号用 `body2`（14sp），本轮补上官方同款的
  0.95 缩放（`screens/AboutScreen.kt:286-300`）。
- 无裸 `lineHeight` / `letterSpacing` / 其它 `fontSize`。

## 5. 色彩与材质

| 项 | 现状 | 判定 |
| --- | --- | --- |
| 语义色板 | 全部读 `MiuixTheme.colorScheme.*`；唯一裸色是 AMOLED 卡片 `#0D0D0D`（官方无 AMOLED 档）与关于页官方 `logoBlend` 的 6 个混合色 | 合规 |
| 三层页面色 | `pageBaseColor()` = `surface`（+AMOLED 黑）；`cardColor()` = `surfaceContainer`（+AMOLED 近黑）；`pageColor()` = 卡片色压深/提亮一档（库无「更凹」档） | 保留，有文档依据 |
| 顶栏 / 底栏 / Rail 材质 | 官方 `GlassTopAppBar` / `GlassNavigationBar` / `GlassNavigationRail`，不传 `style` / `material`，吃 `GlassDefaults.Style` + `dynamicGlassMaterial`；外层 `MiuixTheme(controller)` 提供 `LocalColorSchemeMode`，Monet 下 tint 生效 | 合规 |
| 顶栏 bandBrush | 显式传 `GlassTopAppBarDefaults.bandBrush(pageBaseColor())`，仅为 AMOLED 下让渐变带与页面底色一致 | 合规（有理由） |
| 弹层材质 | `GlassDialog` / `GlassBottomSheet` / `GlassDropdownPreference` / `GlassCard` 全走官方材质与描边、阴影 | 合规 |
| 关于页模糊 | 标题 `textureBlur` 用官方 `BlurDefaults.blurColors` / `MaxBlurRadius` / `NoiseCoefficient` / `DstIn`；背景 `BgEffect` 为官方 example 移植 | 合规（example 复刻） |
| 手写模糊 / 着色 | 仅 `ui/bg/BgEffect*.kt`（官方 example 移植，Apache-2.0 署名）与 `ui/CombinedBackdrop.kt`（官方 example 移植） | 保留 |

## 6. 动效与交互反馈

| 位置 | 现状 | 判定 |
| --- | --- | --- |
| 主题逐色过渡 | `Animatable` + `GlassMotion.default()`；53 个颜色角色全量插值（本轮复核 `Colors.copy` 53 字段与 `lerpColors` 一一对应） | 合规 |
| 主按钮进度填充 | `animateFloatAsState` + `GlassMotion.navContentFloat()` | 合规 |
| Tab 切换 | `PagerNavigationSpringSpec` + `springAnimateToPage` + `pagerGestureOverride(CrossAxis)` | 合规 |
| 页面转场 | `NavTransitions.MiuixDefault` / `Modal` 预设映射；圆角 `rememberNavSystemCornerRadius()` | 合规 |
| 列表滚动 | `overScrollVertical` + `scrollEndHaptic` + `nestedScroll(MiuixScrollBehavior)` | 合规 |
| 关于页头部 | 图标 / 标题 / 版本按滚动进度淡出 + 缩到 0.95；顶栏标题本轮改为官方 `tween(200)` + 0.45 阈值（`ui/PageChrome.kt:236-248`） | 对齐官方 |
| 背景渐变动画 | `spring(dampingRatio = 0.9f, stiffness = 35f)`，与官方 `BgEffectBackground.kt` 逐参一致 | example 复刻 |
| 弹层 / 下拉 / 底栏 | 组件内置 `GlassMotion`（popup/dialog/sheet/nav 弹簧），调用点无自定插值 | 合规 |
| 按压反馈 | `clickable` + `LocalIndication`（官方 `MiuixIndication`）；`ProgressButton` 与官方 Button 同路径 | 合规 |

## 7. 状态与可访问性

| 检查项 | 现状 | 判定 |
| --- | --- | --- |
| 禁用 / 选中 / 按压 | Preference 行、Switch、Slider、Dropdown、DialogButton、NavigationBar/Rail 全部由官方组件内部处理；`ProgressButton` 用 `clickable(enabled = …)` + `Role.Button`，本轮补 `LocalContentColor` 使内容色语义与官方 `Button` 一致 | 对齐 |
| 最小触摸目标 | `IconButton` 默认 40×40dp（官方 `IconButtonDefaults`）；`BasicComponent` 行高 ≥56dp；底栏/顶栏按钮尺寸由库内部决定 | 合规 |
| 语义角色 | 弹层删除用 `GlassDialogButtonRole.Destructive`；返回键 `contentDescription = "返回"`；素材清除 `contentDescription = "清除"`；导航项均有 `contentDescription`；装饰图标 `null` | 合规 |
| 图标风格 | 底栏 / 侧栏（目的地入口）本轮改为填充形态 `FolderFill` / `SettingsFill`（`All` 无 Fill 变体），其余动作图标保持线框，符合 `miuix-skills/verify.md` 的 icon-style 检查 | 已改 |
| 大字体 / RTL | 返回箭头 RTL 镜像；文本全用 `sp` 与 textStyles；未做超长文案截断专项测试 | 未覆盖（见 §9） |

## 8. 保留项（不是轮子）

| 项 | 原因 |
| --- | --- |
| `ui/ProgressButton.kt` | 库无「带进度填充的 Button」；容器/尺寸/配色/语义已对齐官方 `Button` |
| `ui/Widgets.kt` `PrimaryActionBar` | 库只有浮动胶囊式 `GlassActionBar`（选中项操作），没有通栏带进度主操作条 |
| `ui/Widgets.kt` `PreviewStage` / `IconSizes` / `NoteText` | 业务画布、项目级尺寸表、说明段落；均为官方组件 + token 组合 |
| `ui/PageChrome.kt` `Os4ListPage` / `pageContentPadding` / `pageScrollModifiers` | 官方 example 级页面骨架，为满足「录制层与顶栏兄弟」「弹层宿主」硬约束而集中成一处 |
| `ui/GlassScope.kt` `PageTopBar` / `ContentBackdropBox` | 同上；内部只组合官方顶栏与录制层 |
| `ui/CombinedBackdrop.kt`、`ui/bg/*` | 官方 example 源码移植（example 不发布，无法 import） |
| `ui/AnimatedTheme.kt` | 库无主题颜色过渡能力；已用 `GlassMotion.default()` |
| `ui/Adaptive.kt` / `ui/SystemInsets.kt` | 官方 example 的阈值/多窗口判定；库内部 insets 函数为 internal，无法直接调用 |
| `screens/ToolScreen.kt` `SubtitleField` | 字幕需多行输入，新基线 `TextFieldPreference` 仅单行，不适用 |

## 9. 验证与未覆盖

- 编译：`:assembleDebug`、`:assembleRelease`（R8）均通过；基线 `2cbbe810` 仅 `Album1` 改名这一处编译破坏。
- 官方 example：`:example:android:assembleDebug` 通过，`Miuix-v1.1.0(1630)-debug.apk` 安装到模拟器，
  对照设置页 / 关于页 / 底栏图标与材质。
- 本项目 debug 包装机：主页、作品空态、工具页、主题页 + 下拉玻璃浮层、深色 AMOLED 设置页、
  关于页首屏与滚动后（顶栏标题淡入 + 返回键玻璃胶囊 + 渐变淡出）截图核对正常。
- 未覆盖：真机 GPU 上的模糊质感、API 33 以下（minSdk 33，无此分支）、Monet 动态取色的四套配色截图、
  分屏/横屏大圆角、超长文案与大字体、真实生成任务中的进度按钮动画（需素材走文件选择器）。
