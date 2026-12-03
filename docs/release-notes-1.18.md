1.18 主要改动

升级
- Miuix 基线升到 02da3840（v0.9.5-rc04，55 个提交）。工具链同步：Kotlin 2.5.0、Compose Multiplatform 1.13.0 正式版、Gradle 9.9.3；AGP 仍是 9.5.3，compileSdk 仍是 37.2。
- 上游这一轮四个玻璃组件的尺寸与动画默认值没有变化，版式比例不需要重调。

图标
- 换成库内置的可变符号图标（miuix-icons-symbol）：上游删除了 miuix-glass-icons 与 miuix-icons 两个模块，全部入口合并成一套 MiuixIcons.Symbol。
- 层级改用字重区分：主入口用常规字重，设置 / 关于 / 文件行细一档。行首图标从 28dp 收到 24dp（符号图标自身是 24dp 画布），顶栏玻璃按钮里仍是 28dp。

调整（自造实现换成官方结构）
- 页面录制层改用 rememberLayerBackdrop(backgroundColor = …)：底色垫在同一次录制里，不再手写 drawRect + drawContent；关于页背景是整屏渐变，仍然不垫。
- 底栏删除手写的底部留白布局：底部安全区与横向挖孔交给 GlassNavigationBar 自己处理，不会再和库叠成双重留白。
- 作品操作面板消费官方内容内边距，标题区不会压住第一行。

修复
- 分屏 / 自由窗口下页面四角被设备屏幕圆角裁掉一截（多窗口时不再做圆角裁剪）。
- 底部安全区较矮的机型上，底栏多留 8dp 空带（改由组件按官方三档取值）。

说明
- 功能、设置项、版式都没有变，本轮只做基线升级与实现方式的对齐。
- 玻璃质感仍建议真机确认；模拟器请用 -gpu host 启动。逐项差异见 docs/miuix-baseline-e7c108ee-to-02da3840-diff.md。
