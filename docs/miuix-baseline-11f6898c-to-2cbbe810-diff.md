# Miuix 基线 11f6898c → 2cbbe810（v0.9.5-rc07 + 4）差异与迁移结论

- **上游**：`2cbbe810`（2026-12-29，`library(icons): Add Font variable symbol (#561)`），
  `HEAD^{tree} = b7dc1612dbc33f10b04848d2231cb6d01e0cdcdf`；
  相对上一轮基线 `11f6898c`（`v0.9.5-rc06` + 48，2026-12-27）走了 **26 个提交**。
  上游最新 release tag 是 **`v0.9.5-rc07`**（`fd21be92`，2026-12-29），main 在其上多 4 个提交。
- **落地方式**：`../miuix` 已在 `2cbbe810`（本地补丁 `workingDir = rootDir` 仍在）；
  `scripts/setup-miuix.sh` 的 `PINNED_REF` / `PINNED_TREE` 已同步。
- **一句话**：这一轮以**玻璃 / 模糊 / squircle 渲染管线性能与正确性修复**为主，外加
  **符号图标改名归一化**、**新增 `TextFieldPreference`**、**`GlassBottomSheet` 静止头部上下文**；
  工具链（AGP 9.5.3 / Kotlin 2.5.0 / CMP 1.13.0 / compileSdk 37.2 / Gradle 9.9.4）**零变化**。

## 1. 工具链

| 项 | 旧 | 新 | 出处 |
| --- | --- | --- | --- |
| Gradle wrapper | 9.9.4 | 不变 | — |
| Kotlin / CMP / AGP | 2.5.0 / 1.13.0 / 9.5.3 | 不变 | — |
| compileSdk / targetSdk（上游） | 37.2 / 37 | 不变（`BuildConfig.kt`） | — |
| activity-compose | 1.13.1 | 不变 | — |

宿主无需改版本号。`build.gradle.kts` 只更新了注释里的基线 hash 与 `versionCode/versionName`。

## 2. 上游库变化（按类别）

### 2.1 符号图标名称归一化（`45e8c6bc`）+ 新增 Font（`2cbbe810`）

- `45e8c6bc` 批量重命名 `MiuixIcons.Symbol.*`（`Album1` → `SmartAlbum`、`Album2` → `Album`、
  `Close1` → `Close`、`Th*` → `Calendar*`、`Camera1/2` → `CameraLens/CameraFill` 等），
  并修正 `MiuixIcons.Symbol` 对象生成。
- **本项目命中 1 处**：`ui/ToolCatalog.kt` 的 `Album1` → `SmartAlbum`（同一图形，视觉不变）。
  其余用到的 22 个符号名（`All` / `Back` / `ChevronBackward` / `Clear` / `Compress` / `ConvertFile` /
  `ConvertToGif` / `Delete` / `Download` / `Edit` / `File` / `Folder` / `GridView` / `Image` / `Info` /
  `Merge` / `MotionPhoto` / `Play` / `Settings` / `Share` / `Theme` / `VerticalSplit`）编译通过，未改名。
- `2cbbe810` 只新增 `Font` 符号与文档别名，无影响。

### 2.2 新增 `TextFieldPreference`（`bc8c16f1`）

- `miuix-preference` 新增单行「左标题 + 右对齐输入」偏好行（最小高 56dp、`BasicComponentDefaults.InsideMargin`
  16dp、标题最多占半宽、`TextFieldLineLimits.SingleLine`）。
- 官方 example `component/TextFieldSection.kt` 新增 `textFieldPreferenceSection()`。
- **本项目评估**：`ToolScreen` 的字幕输入是多行 `TextField`（GIF 字幕按 `\n` 逐行绘制），
  改成单行会丢多行能力，**不替换**；继续沿用官方 `TextField` + 独立卡片的摆法。

### 2.3 `GlassBottomSheet`（`fafcda2e` / `bd59d5be` / `ab8cf257`）

- `progressiveBlur = false` 时给头部动作提供 **resting header context**：`GlassIconButton` 继承头部
  按钮尺寸与 `buttonMaterial()/buttonFill()`，但**不画玻璃面、阴影与 bloom stroke**；滚动到内容下方才变玻璃。
- `progressiveBlur = true` 的顶部 scrim 改取 `MiuixTheme.colorScheme.surfaceContainer`
  （原来取 `containerColor` 派生），透明度曲线同步调整（0.36 → 0.03）。
- `containerColor` 默认值简化成 `GlassBottomSheetDefaults.containerColor()`（不再按 backdrop 分支）。
- 官方 `GlassBottomSheetDemo` 的头部动作统一为 `GlassIconButton`（`Close` / `Ok`）。
- **本项目**：`FileActionSheet` 没有头部动作、也不传 `progressiveBlur` / `containerColor`，照旧吃默认，
  无需改动；已确认面板标题与三行动作正常显示。

### 2.4 玻璃 / 模糊 / squircle 渲染优化（13 个提交）

`abf5e6d5`（Android spatial backdrop filter 缓存，防裁剪接缝）、`7dd643f7`（blur Unit 返回与 dither 统一）、
`3072499a`（material overlay helpers / dead squircle code 清理）、`4e515834` / `9d4a4042` / `4129aef7` /
`4297de6d` / `b6fe0599` / `3552609e` / `332b4480` / `b461048b` / `c169fe86` / `b4d4fc0a` / `fefae382`
（shader 合并、blur 半径/曲线调优、squircle 路径与阴影缓存、dither 折叠、Skiko 门控）。

- **可见默认值变化**：`GlassTopAppBarDefaults.ProgressiveBlurRadius` **32dp → 20dp**；
  新增 `GlassTopAppBarDefaults.ProgressiveBlurOverhang = 18dp`（`GlassSearchOverlayDefaults` 复用它）。
- 公共 API 签名未变（`progressiveTextureBlur` 被内部换为 `progressiveTextureBlurBand`，
  但只在库内部使用，本项目不直接调用）。
- **本项目**：不写死这两个值，无改动。

### 2.5 导航与弹层交互修复（`0897f512` / `73b8e854`）

- `0897f512`：中断的导航吸附物理对齐、退出中页面释放输入；新增 `NavSettlePhysicsTest` /
  `NavInputOpacityTest` / `NavGestureLifecycleTest`。
- `73b8e854`：弹层退场动画期间释放触摸（popup / list popup / glass popup），避免退场中误触页面或重开锚点；
  `GlassPopup` 的 `interactive` / `dismissible` 跟随 `show`，`GlassDropdownPreference` 的
  `enableTouchBlocking = show`。
- **本项目**：直接受益，调用点无改动。

### 2.6 `NumberPicker`（`c27bc93b`）

- 拖动与惯性释放时发出数值变化（此前可能只在停止后才回调），补 500 行单测。
- **本项目未使用 `NumberPicker`**。

### 2.7 构建（`fd21be92` / `853eaa33` / `923ed380`）

- Maven Central 发布聚合为单 release bundle；CI 按受影响模块按需跑；Gradle build cache。
- 仅影响上游发布，不影响 composite build。

## 3. 对项目代码的影响汇总

| 影响 | 位置 | 处理 |
| --- | --- | --- |
| 符号改名 `Album1` → `SmartAlbum` | `ui/ToolCatalog.kt` | 已改（同一图形） |
| `ProgressiveBlurRadius` 32→20dp / 新增 Overhang 18dp | `GlassTopAppBar` / `GlassBottomSheet` | 吃默认，无需改 |
| `GlassBottomSheet` 静止头部 / scrim 颜色 | `screens/LibraryScreen.kt` | 无头部动作、不覆盖默认，无需改 |
| 新增 `TextFieldPreference` | `screens/ToolScreen.kt` 字幕输入 | 多行输入不适用，保留 `TextField` |
| 导航 / 弹层触摸与物理修复 | `App.kt`、`GlassDropdownPreference` 调用点 | 自动生效 |

## 4. 验证

- `:assembleDebug` / `:assembleRelease` 均通过（JDK 21、compileSdk 37.2、AGP 9.5.3）。
- 上游 example APK 同基线编译（`:example:android:assembleDebug` →
  `Miuix-v1.1.0(1630)-debug.apk`），安装到 Android 16（API 36）模拟器（1080×2400 @420dpi）
  对照设置页 / 关于页 / 底栏。
- 本项目 debug 包装到模拟器：主页、作品空态、工具页、主题页（含下拉玻璃浮层）、深色 AMOLED 设置页、
  关于页首屏与滚动后（顶栏标题 + 返回键玻璃胶囊 + 渐变淡出）均正常，logcat 无 `FATAL` / `SIGSEGV`。
