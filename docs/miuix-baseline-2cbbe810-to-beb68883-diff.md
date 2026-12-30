# Miuix 基线 2cbbe810 → beb68883（v0.9.5-rc08 + 1）差异与迁移结论

- **上游**：`beb68883`（2026-12-30，`fix(basic): Add squircle clip to TabRow (#564)`），
  `HEAD^{tree} = 2a74c56bff0bf7e41c45313887b1177a8c61d17d`；
  相对上一轮基线 `2cbbe810`（= `v0.9.5-rc07` + 4，2026-12-29）走了 **13 个提交**（34 个文件，+1788 / −444）。
  上游最新 release tag 是 **`v0.9.5-rc08`**（`14a5fe7c`，2026-12-30），main 在其上多 1 个提交。
- **落地方式**：`../miuix` 已切到 `beb68883`（本地补丁 `workingDir = rootDir` 仍在）；
  `scripts/setup-miuix.sh` 的 `PINNED_REF` / `PINNED_TREE` 已同步；`build.gradle.kts` 只更新了基线注释与
  `versionCode`（22 → 23）/ `versionName`（1.20 → 1.21）。
- **一句话**：这一轮以**玻璃着色器合并与优化**（改 6 个 Glass 组件、新增 `GlassColorBlend` 内部实现）、
  **玻璃底栏/侧栏徽标保圆**、**squircle 缓存与文档**、**玻璃下拉状态修复**、**弹层内容/IME 修复**为主；
  **没有破坏性 API 变更**，旧基线代码可直接编译。

## 1. 工具链

| 项 | 旧 | 新 | 出处 |
| --- | --- | --- | --- |
| Gradle wrapper | 9.9.4 | 不变 | — |
| Kotlin / CMP / AGP | 2.5.0 / 1.13.0 / 9.5.3 | 不变 | — |
| compileSdk / targetSdk（上游） | 37.2 / 37 | 不变（`BuildConfig.kt`） | — |
| activity-compose | 1.13.1 | 不变 | — |

宿主无需改版本号。`build.gradle.kts` 只更新了注释里的基线 hash 与 `versionCode/versionName`。

## 2. 上游库变化（按类别）

### 2.1 玻璃着色器合并与特化（5 个提交）

`5f9d8ace`、`db780fdf`、`48795841`、`b87a3499`、`41c85734`

- 新增 `miuix-glass/internal/GlassColorBlend.kt`（289 行），删除 `internal/GlassShader.kt`（146 行）与
  `internal/GlassUniforms.kt`（147 行）。
- 常见材质栈改为预生成的融合程序（`BlendProgram`：普通 / dither 两档），通用三层以上混合拆成两趟；
  暗色 tint shader 与内置材质的优化着色器改为共享。
- `BackdropEffectScope.kt` 新增公开扩展 `RenderEffect.chainWith(other)`。
- 涉及组件：`GlassActionBar`、`GlassDropdownPopup`、`GlassFloatingActionButton`、`GlassFloatingToolbar`、
  `GlassIconDropdownMenu`、`GlassNavigationBar`、`GlassNavigationRail`、`GlassPanel`、`GlassSecondaryPopup`。
- **本项目**：这些组件全部走库默认材质（`material` / `fill` / `stroke` / `shadow` 都不传），优化自动生效，
  无调用点改动；未直接使用 `RenderEffect.chainWith`。

### 2.2 徽标保持正圆并夹在玻璃栏内（`cc064acc`）

- `Badge.kt` 改为按 `BadgeDefaults.Size` 取正圆尺寸（不再被父布局拉成椭圆），
  `NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail` 同步夹取边界。
- 新增 `BadgeTest` / `GlassNavigationBarBadgeTest`。
- **本项目**：底栏 / 侧栏的 `GlassNavigationItem` 不带 `badge`，未使用 `Badge`，无改动。

### 2.3 squircle 缓存、失效与文档（4 个提交）

`40b062d8`、`3834c4f7`、`f68fd9fb`、`beb68883`

- 缓存默认 squircle 轮廓并收紧离屏边界（`SquircleGeometry.kt` / `SquircleBackground.kt` /
  `SquircleBorder.kt`）；关闭 squircle modifier 节点的自动失效；补 `SquircleModifierTest` /
  `SquirclePathConvexityTest`。
- 文档（`docs/guide/squircle.md` / `docs/zh_CN/guide/squircle.md`）补充：Android API 33+ 使用缓存离屏层，
  圆 / 圆形胶囊（`extension = 1.0f`）与超过 4096px / 4096×2160px² 的尺寸跳过离屏层；明确
  `LocalSquircleEnabled` 默认 `true`、关掉后库组件 / 玻璃表面 / squircle modifier 退回正圆弧。
- `beb68883` 给 `TabRow` 加 squircle 裁剪（`TabRow.kt` 1 行）。
- **本项目**：`TabRow` 未使用。但此前**没有把 `LocalSquircleEnabled` 接到主题设置**（只能吃默认 `true`）；
  本轮补上独立的「平滑圆角」开关并在根部下发，详见 §3。

### 2.4 玻璃下拉快速连点状态粘连修复（`ad63f881`）

- `GlassDropdownPreference` / `GlassDropdownPopup` / `GlassIconDropdownMenu` / `GlassSecondaryPopup`
  修正快速连点时的开合状态和动画状态；新增 `GlassDropdownPreferenceTest`。
- `GlassIconDropdownMenu` 基底材质改用 `GlassMaterials.puredThinGlass(...)`。
- **本项目**：`ThemeScreen` 与 `ToolScreen` 的 `DropdownRow` 走 `GlassDropdownPreference`，
  修复自动生效，无调用点改动。

### 2.5 弹层内容与 IME 修复（`9584eaf5`、`14a5fe7c`）

- `9584eaf5`（#562）：`MiuixPopupUtils` 的 `DialogEntry` / `PopupEntry` 用 `movableContentOf` 延迟插入内容，
  避免开场首帧拿到旧 lambda 捕获；`DialogContentLayout` 同步调整。新增 `OverlayContentUpdateTest`。
- `14a5fe7c`（`v0.9.5-rc08`）：只在关闭**持有焦点**的对话框时隐藏 IME（`hasFocus` 跟踪），
  无输入框的对话框关闭时不再误收键盘。新增 `DialogImeFocusTest`。
- **本项目**：作品页的 `GlassDialog`（删除确认）与 `GlassBottomSheet`（文件操作）都经由弹层宿主绘制，
  两个修复自动生效；删除确认框的弹层内容（标题 / 摘要 / 文件名）在开场帧即时刷新，已实测正常。

## 3. 本项目的适配改动

| # | 维度 | 改动 | 文件 |
| --- | --- | --- | --- |
| 1 | 基线升级 | 切到 `beb68883`，同步 `PINNED_REF` / `PINNED_TREE` 与基线注释，`versionCode 23 / versionName 1.21` | `scripts/setup-miuix.sh`、`build.gradle.kts` |
| 2 | 圆角与形状 / 主题 | 新增独立「平滑圆角」开关（与玻璃开关分开存储），根部下发 `LocalSquircleEnabled` | `data/SettingsStore.kt`、`AppState.kt`、`App.kt`、`screens/ThemeScreen.kt` |
| 3 | 组件结构 | `ProgressButton` 不再复刻官方 `Button` 内部结构（semantics / clickable / Row / min-size / padding），改为外层 `squircleSurface` 轨道 + 官方 `Button` 内容槽 + 进度层 | `ui/ProgressButton.kt` |

### 3.1 为什么补「平滑圆角」开关

- `miuix-skills` `references/theme.md` 明确要求：**`smoothCorners` 与 `blurEnabled` 分开持久化**，
  并在每个 Compose 根部 `CompositionLocalProvider(LocalSquircleEnabled provides …)`。
- 官方 example `ThemeSettingsPage` 的「Appearance & Interaction」分组里也是两个独立开关
  （Enable Squircle Shapes / Enable Blur Effect）。
- 本项目此前只有「玻璃材质」开关，`LocalSquircleEnabled` 一直吃默认 `true`；补上后用户可单独关闭超圆角，
  让卡片、弹层、玻璃表面与 squircle modifier 一起退回正圆弧，与官方行为一致。
- 默认值 `true`（与库默认和官方 starter 一致），存储键 `squircle_enabled`，不影响旧设置。

### 3.2 `ProgressButton` 复用官方 `Button`

旧实现把官方 `Button` 的 `semantics(role = Button)` → `squircleSurface` → `clickable` → `Row`
逐行抄了一份。现在改为：

```
Box(modifier.squircleSurface(trackColor, cornerRadius), propagateMinConstraints = true) {
    Box(Modifier.matchParentSize().drawBehind { 画 width * progress 的填充 })  // 被同一 squircle 裁剪
    Button(background = Transparent, colors/contentColor/minWidth/minHeight/insideMargin/indication …) { content() }
}
```

- 交互语义（`Role.Button`、`enabled` 的 disabled 语义、`LocalContentColor`、波纹）、最小尺寸与内边距、
  按压反馈全部由官方 `Button` 负责，上游以后改 Button 内部行为会自动跟随。
- 轨道与进度填充仍由外层 `squircleSurface` 绘制与裁剪，填充两端继续跟随圆角。
- 进度填充动画仍用 `GlassMotion.navContentFloat()`（未改）。

## 4. 验证

- `bash scripts/setup-miuix.sh`：基线校验通过（HEAD `beb68883`），本地补丁仍在，AGP 9.5.3 对齐。
- `./gradlew :assembleDebug --console=plain`：通过（基线切换后**未改任何源码**即编译通过）。
- `./gradlew :assembleRelease --console=plain`：见 `docs/os4-round14-audit.md` §9。
- 官方 example：`./gradlew :example:android:assembleDebug` 通过；
  `Miuix-v1.1.0(1643)-debug.apk` 安装到 Android 16（API 36）模拟器（1080×2400 @420dpi，GPU 为宿主 AMD 显卡）。
- 本项目 debug 包安装到同一模拟器，实测：主题页新增开关、平滑圆角开关开/关与持久化（`squircle_enabled`
  写入 `shared_prefs/gifhelper_settings.xml`）、玻璃开/关降级、深色 + AMOLED、作品弹层与删除确认框、
  关于页、工具页 `ProgressButton`（禁用 / 启用 / 生成中 65% 进度）、下拉玻璃浮层，均正常。
