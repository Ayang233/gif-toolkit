# OS4 第 14 轮：全项目自造轮子扫描（基线 beb68883）

> 审计对象：`src/androidMain/kotlin/com/ayang/giftoolkit` 全部 36 个 `.kt`（UI 相关 15 个逐行复核）。
> 参照：`../miuix` @ `beb68883`（= `v0.9.5-rc08` + 1，2026-12-30）、官方 `example/shared`、
> `../miuix-skills`（`skills/miuix/references/{surfaces,layout,groups,preferences,overlays,theme,blur,navigation,optional,verify}.md`）。
> 验证环境：Android 16（API 36）模拟器 1080×2400 @420dpi，GPU 为宿主机 AMD 显卡；
> 官方 example APK（`top.yukonga.miuix.uitest.debug`，`Miuix-v1.1.0(1643)-debug.apk`）与
> 本项目 debug / release 包同机安装对照。

## 0. 结论

上一轮（1.20，`2cbbe810`）已完成「自造 → 官方」的主体替换；本轮先升到最新基线 `beb68883`（13 个提交，
无破坏性 API 变更，**未改源码即编译通过**），再按 7 个维度重扫，并对照 `miuix-skills` 逐项核对。
本轮实际改动 3 处：

| # | 维度 | 改动 | 文件 |
| --- | --- | --- | --- |
| 1 | 基线升级 | `PINNED_REF/TREE` → `beb68883` / `2a74c56b…`，版本 `1.21 (23)` | `scripts/setup-miuix.sh`、`build.gradle.kts` |
| 2 | 圆角与形状 / 主题 | 补「平滑圆角」独立开关并根部下发 `LocalSquircleEnabled`（与玻璃开关分开持久化） | `data/SettingsStore.kt`、`AppState.kt`、`App.kt`、`screens/ThemeScreen.kt` |
| 3 | 组件结构 / 状态与可访问性 | `ProgressButton` 改为官方 `Button` + 外层 `squircleSurface` 轨道 + 进度层，删除对 Button 内部结构的复刻 | `ui/ProgressButton.kt` |

其余维度在最新基线上复核**没有新的手写组件 / 手写模糊 / 手写缓动 / 手写 token**。

## 1. 组件结构与布局实现

| 检查项 | 现状 | 判定 | 证据 |
| --- | --- | --- | --- |
| 页面骨架 | `Os4ListPage` 组合官方 `Scaffold` + `GlassTopAppBar`/`TopAppBar` + `LazyColumn` + `VerticalScrollBar`；结构（录制层与顶栏兄弟、弹层宿主在录制层外、`contentWindowInsets = 0`）与 `miuix-skills` 的 OS4 starter 一致，差异仅为本项目硬约束所需的集中封装 | 合规组合 | `ui/PageChrome.kt:155` |
| 卡片 | 主内容 `GroupCard` 只套官方 `Card`（12dp 外边距 + `insideMargin` 透传）；关于页 / 弹层用官方 `GlassCard` | 合规 | `ui/Widgets.kt:157`、`screens/AboutScreen.kt:187`、`screens/LibraryScreen.kt:274` |
| 列表项 | 全部官方行组件：`ArrowPreference`、`BasicComponent`、`SwitchPreference`、`SliderPreference`、`GlassDropdownPreference`、`ColorPalette`；无手写 `Row + clickable + padding` | 合规 | `HomeScreen.kt:41`、`Widgets.kt:263/288/313`、`LibraryScreen.kt:291` |
| 对话框 | 删除确认走官方 `GlassDialog` + `GlassDialogButton`（取消默认角色 / 删除 `Destructive`、12dp 等宽按钮组） | 合规 | `screens/LibraryScreen.kt:119-152` |
| 底部弹层 | 文件操作面板走官方 `GlassBottomSheet` + `GlassCard` + `BasicComponent`；`innerPadding` 消费、默认 `insideMargin` 12dp、`navigationBarsPadding()` + 16dp 收尾 | 合规 | `screens/LibraryScreen.kt:243` |
| Tab 行 | 项目无页内 Tab；主题模式 3 档用官方 `GlassDropdownPreference`（与官方 starter `SettingsShell.kt` 的 Color mode 一致） | 无自造 | `screens/ThemeScreen.kt` |
| 按钮 | 结果卡用官方 `Button`；主操作条 `ProgressButton` 改为**外层 `squircleSurface` + 官方 `Button`（透明底）+ 进度层**，语义 / 点击 / 波纹 / 内边距全部由官方 Button 负责 | 已改（库无「进度填充 Button」） | `ui/ProgressButton.kt:49-107` |
| 顶栏返回键 | 玻璃档 `GlassIconButton` + `ChevronBackward` 28dp；普通档 `IconButton` + `Back` 24dp，RTL 镜像，逐行对齐官方 `BackNavigationIcon.kt` | 合规 | `ui/GlassScope.kt:205-243` |
| 底栏 / 侧栏 | 官方 `GlassNavigationBar`（`capsuleMaxWidth` + `widthIn`）与 `GlassNavigationRail`；底栏在 `Scaffold.bottomBar` 槽位、Rail 叠在内容上 | 合规 | `App.kt:276-405`、`App.kt:461` |
| 关于页头部 | 图标盒 `squircleSurface(Color.White, 24.dp)` + 88dp 图；标题 `textureBlur` 采样渐变；`GlassCard` 列表；对齐官方 `AboutPage.kt` | 合规（example 复刻） | `screens/AboutScreen.kt:226-301` |
| 新基线组件 | `TextFieldPreference`（单行）不适用于多行字幕输入；`GlassActionBar` 是选中项操作条，不是通栏主操作条；`GlassSegmentedTabRow` 与主题页下拉二选一，官方 starter 用下拉 | 不替换，理由成立 | §8 |

## 2. 尺寸与间距

| 位置 | 取值 | 官方来源 / 对照 | 判定 |
| --- | --- | --- | --- |
| 卡片水平外边距 / 组间距 | 12dp | 官方 `padding(horizontal = 12.dp).padding(bottom = 12.dp)`；取 `GlassTopAppBarDefaults.HorizontalPadding` | 对齐 |
| 卡片圆角 / 内边距 | `CardDefaults.CornerRadius`(16dp) / `PaddingValues(16.dp)` | `Card.kt`、官方 `CardSection.kt` / `ColorPickerSection.kt` | 对齐 |
| 行高 / 行内边距 / 图文间距 | 56dp / 16dp / 8dp | `BasicComponent` / Preference 默认值，调用点不覆盖 | 对齐 |
| 分组标题 / 说明段落 | `SmallTitle`（`subtitle`，28/8dp）；`NoteText` 用 `SmallTitleDefaults.InsideMargin` + `footnote1` | `SmallTitleDefaults.InsideMargin` | 对齐 |
| 输入框 | 独立卡片，水平 12dp + 底部 12dp；内部吃 `TextFieldDefaults.InsideMargin` | 官方 `TextFieldSection.kt` | 对齐 |
| 底部弹层 | 默认 `insideMargin` 12dp（不另加水平 padding）；`innerPadding` + `navigationBarsPadding()` + 16dp | 官方 `GlassBottomSheetDemo.kt`（demo 因 `insideMargin = 0` 才另加 12dp） | 对齐 |
| 对话框按钮 | 等宽 + 12dp 间距 | `GlassDialogDemo.kt` | 对齐 |
| 主操作条 | 左右 24dp、顶 20dp、底 `max(24dp, 系统底部安全区 + 8dp)` | 通栏条无库组件；`GlassNavigationBar` 胶囊公式不适用于通栏 | 合规 |
| 浮动底栏 / 侧栏 | 横向 24dp；`GlassNavigationBarDefaults.maxWidth(itemCount)`；Rail 让位 `(ExpandedWidth + Margin) * progress` | 官方 `GlassPage.kt` / `AppContent.kt` | 对齐 |
| 图标尺寸 | 行 24dp / 顶栏动作 28dp / 空态 44dp / 媒体占位 24dp | 符号图标默认 24dp；官方顶栏 28dp；`IconButton` 最小 40dp 由库保证 | 合规 |
| 进度按钮 | `minHeight 40dp` / `insideMargin 16×13` / `cornerRadius 16dp` 全部取 `ButtonDefaults` | 本轮改为官方 `Button` 后自动跟随 | 对齐 |
| 底部安全区 | `navigationBars ∪ displayCutout ∪ captionBar` 取大 | 与库内部 `rememberNavigationBarBottomInset()` 同源 | 合规（库内部 API 不公开） |

## 3. 圆角与形状

- 全项目**没有**手写 `clip(RoundedCornerShape(...))` / `CircleShape` / `background(shape)`：
  - 预览舞台 / 动画预览：`squircleSurface(pageColor(), CardDefaults.CornerRadius)`（`ui/Widgets.kt:386`、`screens/ToolScreen.kt:456`）；
  - 关于页图标盒：`squircleSurface(Color.White, 24.dp)`（`screens/AboutScreen.kt:246`）；
  - 关于页标题 `textureBlur` 形状：`rememberSquircleShape(GlassShape(16.dp))`（`screens/AboutScreen.kt:147`），等价官方 `rememberSurfaceShape(16.dp)`；
  - `ProgressButton`：外层 `squircleSurface` 裁剪轨道与进度，内部官方 `Button` 继续用同一 `cornerRadius`（`ui/ProgressButton.kt:77-107`）。
- 对话框 / 底部弹层 / 顶栏 / 底栏 / Rail / 下拉浮层全部由 `miuix-glass` 的 `GlassShape` 路径解析，调用点不传 shape。
- **本轮补齐**：根部下发 `LocalSquircleEnabled provides app.squircleEnabled`（默认 `true`），并在主题页提供独立开关。
  关闭后库组件、玻璃表面与 squircle modifier 全部退回正圆弧（`miuix-squircle/LocalSquircleEnabled.kt`）；
  已实测开关写入 `squircle_enabled` 且卡片轮廓即时切换。
- 结论：普通圆角与 squircle 的选用正确，对话框与底部弹层走 squircle 路径，且超圆角可整体降级。

## 4. 字阶与排版

- 除关于页标题外，所有文本均取自 `MiuixTheme.textStyles`（`body1` / `body2` / `button` / `footnote1` /
  `headline1` / `subtitle`，后者由 `SmallTitle` / `BasicComponent` 内部取）。
- 关于页标题 `fontSize = 35.sp` + `FontWeight.Bold` 与官方 `AboutPage.kt:288-289` 逐参一致（官方 example
  本身就没有对应 textStyle）；版本号用 `body2`（14sp，与官方 `14.sp` 同值，且走 token）。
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
| 新基线玻璃着色器 | `GlassColorBlend` 合并优化对内置材质自动生效；本项目不传 `material`，无调用点改动 | 自动吸收 |

## 6. 动效与交互反馈

| 位置 | 现状 | 判定 |
| --- | --- | --- |
| 主题逐色过渡 | `Animatable` + `GlassMotion.default()`；53 个颜色角色全量插值（`Colors.copy` 字段复核一致） | 合规 |
| 主按钮进度填充 | `animateFloatAsState` + `GlassMotion.navContentFloat()` | 合规 |
| Tab 切换 | `PagerNavigationSpringSpec` + `springAnimateToPage` + `pagerGestureOverride(CrossAxis)` | 合规 |
| 页面转场 | `NavTransitions.MiuixDefault` / `Modal` 预设映射；圆角 `rememberNavSystemCornerRadius()` | 合规 |
| 列表滚动 | `overScrollVertical` + `scrollEndHaptic` + `nestedScroll(MiuixScrollBehavior)`，`overscrollEffect = null` | 合规 |
| 关于页头部 | 图标 / 标题 / 版本按滚动进度淡出 + 缩到 0.95；顶栏标题 `animateFloatAsState(tween(200))` + 0.45 阈值（对齐官方 `AboutPage.kt:135-140`） | 对齐官方 |
| 背景渐变动画 | `spring(dampingRatio = 0.9f, stiffness = 35f)`，与官方 `BgEffectBackground.kt` 逐参一致 | example 复刻 |
| 弹层 / 下拉 / 底栏 / 对话框 | 组件内置 `GlassMotion`（popup/dialog/sheet/nav 弹簧）；新基线修复快速连点下拉状态粘连，自动生效 | 合规 |
| 按压反馈 | `ProgressButton` 改用官方 `Button` 后与其它 Button 共用同一条 clickable + `LocalIndication`（官方 `MiuixIndication`）路径 | 已改 / 合规 |

## 7. 状态与可访问性

| 检查项 | 现状 | 判定 |
| --- | --- | --- |
| 禁用 / 选中 / 按压 | Preference 行、Switch、Slider、Dropdown、DialogButton、NavigationBar/Rail 全部由官方组件内部处理；`ProgressButton` 的 `Role.Button` / disabled 语义 / `LocalContentColor` / 波纹改由官方 `Button` 承载 | 对齐 |
| 最小触摸目标 | `IconButton` 默认 40×40dp；`BasicComponent` 行高 ≥56dp；底栏/顶栏按钮尺寸由库内部决定 | 合规 |
| 语义角色 | 弹层删除用 `GlassDialogButtonRole.Destructive`；返回键 `contentDescription = "返回"`；素材清除 `contentDescription = "清除"`；导航项均有 `contentDescription`；装饰图标 `null` | 合规 |
| 图标风格 | 底栏 / 侧栏（目的地入口）填充形态 `FolderFill` / `SettingsFill`（`All` 无 Fill 变体），其余动作图标线框，符合 `miuix-skills/verify.md` icon-style | 合规 |
| 新开关 | 「平滑圆角」与「玻璃材质」独立持久化（`squircle_enabled` / `glass_enabled`），符合 miuix-skills `theme.md` | 已补 |
| 弹层输入法 | 新基线只在关闭持有焦点的对话框时隐藏 IME；本项目确认框无输入框，关闭时不再误收键盘 | 自动吸收 |
| 大字体 / RTL | 返回箭头 RTL 镜像；文本全用 `sp` 与 textStyles；未做超长文案截断专项测试 | 未覆盖（见 §9） |
| 进度按钮文字对比度 | 生成中文字色在进度 0.45 处整体切换，填充边界经过文字时个别字符压在两块底色交界（既有设计，非本轮引入） | 已知小瑕疵 |

## 8. 保留项（不是轮子）

| 项 | 原因 |
| --- | --- |
| `ui/ProgressButton.kt` | 库无「带进度填充的 Button」；本轮已改为官方 `Button` + 轨道/进度层的薄封装，不再复刻 Button 内部 |
| `ui/Widgets.kt` `PrimaryActionBar` | 库只有浮动胶囊式 `GlassActionBar`（选中项操作），没有通栏带进度主操作条 |
| `ui/Widgets.kt` `PreviewStage` / `IconSizes` / `NoteText` | 业务画布、项目级尺寸表、说明段落；均为官方组件 + token 组合 |
| `ui/PageChrome.kt` `Os4ListPage` / `pageContentPadding` / `pageScrollModifiers` | 官方 example 级页面骨架，为满足「录制层与顶栏兄弟」「弹层宿主」硬约束而集中成一处 |
| `ui/GlassScope.kt` `PageTopBar` / `ContentBackdropBox` | 同上；内部只组合官方顶栏与录制层 |
| `ui/CombinedBackdrop.kt`、`ui/bg/*` | 官方 example 源码移植（example 不发布，无法 import） |
| `ui/AnimatedTheme.kt` | 库无主题颜色过渡能力；已用 `GlassMotion.default()` |
| `ui/Adaptive.kt` / `ui/SystemInsets.kt` | 官方 example 的阈值/多窗口判定；库内部 insets 函数为 internal，无法直接调用 |
| `screens/ToolScreen.kt` `SubtitleField` | 字幕需多行输入，`TextFieldPreference` 仅单行，不适用 |

## 9. 验证与未覆盖

- **编译**：`bash scripts/setup-miuix.sh` 通过（HEAD `beb68883`、tree `2a74c56b…`、补丁在、AGP 对齐）；
  `:assembleDebug`、`:assembleRelease`（含 `lintVitalRelease`）均通过；release 包 3.09MB。
- **官方 example**：`:example:android:assembleDebug` 通过，`Miuix-v1.1.0(1643)-debug.apk` 安装到模拟器，
  与项目同机对照首页 / 设置 / 弹层材质。
- **本项目 debug 包（新基线）实测**：
  - 主题页新增「平滑圆角」开关，开/关写入 `shared_prefs/gifhelper_settings.xml`（`squircle_enabled`），
    卡片圆角轮廓随之在 squircle / 正圆弧之间切换；
  - 主题模式下拉玻璃浮层（模糊、描边、圆角、选中勾）正常；
  - 深色 + AMOLED（纯黑页面 / `#0D0D0D` 卡片 / 文字对比度）正常；
  - 关闭玻璃后：顶栏退回普通 `TopAppBar`、底栏退回实心胶囊 fallback，无色差方块；
  - 作品页 → 文件操作 `GlassBottomSheet`（标题、`GlassCard` 三行、导航条留白）正常；
  - 删除确认 `GlassDialog`（删除后立即弹出、弹层退场正常、两个等宽按钮 + Destructive 红）正常；
  - 关于页（渐变背景、squircle 图标盒、标题 `textureBlur` 采样、版本号、`GlassCard` 链接）正常；
  - 工具页（GIF 压缩）真实素材任务：`ProgressButton` 禁用态 / 启用态 / 生成中 `取消生成 · 65%`
    （进度填充在 squircle 内裁剪、微调按钮可取消）渲染正常。
- **本项目 release 包**：安装到模拟器，版本 `1.21 (23)`，首页（深色 AMOLED + 玻璃关闭）冒烟正常。
- **未覆盖**：真机 GPU 上的模糊质感、API 33 以下（minSdk 33，无此分支）、Monet 动态取色四套配色截图、
  横屏/分屏/宽屏 Rail 展开态、超长文案与大字体、对话框键盘焦点（本项目无输入型对话框）、
  `ProgressButton` 在 0.45–0.6 区间文字压边界的对比度优化（见 §7）。
