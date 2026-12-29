package com.ayang.giftoolkit.ui

import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.SmartAlbum
import top.yukonga.miuix.kmp.icon.symbol.Compress
import top.yukonga.miuix.kmp.icon.symbol.ConvertFile
import top.yukonga.miuix.kmp.icon.symbol.ConvertToGif
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Merge
import top.yukonga.miuix.kmp.icon.symbol.MotionPhoto
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.VerticalSplit
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/** 一个工具入口。id 是路由参数，也是导出文件的命名前缀。 */
enum class Tool(
    val id: String,
    val title: String,
    val summary: String,
    val group: String,
    val acceptsMultiple: Boolean,
    val mime: String,
) {
    VIDEO_TO_GIF("video2gif", "视频转 GIF", "截取片段，自定义分辨率与帧率", "创建", false, "video/*"),
    MVIMG_TO_GIF("mvimg2gif", "动态照片转 GIF", "提取内嵌视频，可做防抖", "创建", false, "image/jpeg"),
    IMAGES_TO_GIF("images2gif", "图片合成 GIF", "多张图片按顺序合成动图", "创建", true, "image/*"),

    GIF_EDIT("edit", "GIF 编辑", "裁剪、旋转、镜像、倒放、字幕", "处理", false, "image/gif"),
    GIF_COMPRESS("compress", "GIF 压缩", "降尺寸、抽帧、减色", "处理", false, "image/gif"),
    GIF_CONNECT("connect", "GIF 拼接", "多个 GIF 首尾相接", "处理", true, "image/gif"),
    GIF_PUZZLE("puzzle", "GIF 拼图", "2~4 个画面同屏播放", "处理", true, "image/gif"),

    GIF_SPLIT("split", "GIF 分解", "拆成逐帧 PNG 并打包", "输出", false, "image/gif"),
    GIF_TO_VIDEO("tovideo", "GIF 转视频", "导出为 MP4 视频", "输出", false, "image/gif"),
    GIF_PLAYER("player", "GIF 播放", "调速、逐帧浏览", "输出", false, "image/gif"),
    ;

    /**
     * 列表行里对应的符号。
     *
     * 用库内置的可变符号图标（`miuix-icons-symbol`）：v0.9.5-rc03 起官方移除了
     * `miuix-glass-icons` 与 `miuix-icons` 两个模块，全部入口共用 `MiuixIcons.Symbol`，
     * 十个工具在符号集里都有现成图形，不需要自绘，也不用再混"定色族 / 线框族"两套。
     *
     * 两处改名：旧 `Glass.Album` → `Symbol.Album1`，旧 `Glass.ImageOutline` → `Symbol.Image`。
     */
    val icon: VariableSymbol
        get() = when (this) {
            VIDEO_TO_GIF -> MiuixIcons.Symbol.ConvertToGif
            MVIMG_TO_GIF -> MiuixIcons.Symbol.MotionPhoto
            IMAGES_TO_GIF -> MiuixIcons.Symbol.SmartAlbum
            GIF_EDIT -> MiuixIcons.Symbol.Edit
            GIF_COMPRESS -> MiuixIcons.Symbol.Compress
            GIF_CONNECT -> MiuixIcons.Symbol.Merge
            GIF_PUZZLE -> MiuixIcons.Symbol.GridView
            GIF_SPLIT -> MiuixIcons.Symbol.VerticalSplit
            GIF_TO_VIDEO -> MiuixIcons.Symbol.ConvertFile
            GIF_PLAYER -> MiuixIcons.Symbol.Play
        }

    /** 工具页里主按钮的文案。 */
    val actionText: String
        get() = when (this) {
            GIF_PLAYER -> "加载并播放"
            GIF_SPLIT -> "导出图像包"
            GIF_TO_VIDEO -> "导出视频"
            else -> "开始生成"
        }

    companion object {
        fun fromId(id: String): Tool? = entries.firstOrNull { it.id == id }

        /** 按分组顺序返回，供主页分块渲染。 */
        val grouped: List<Pair<String, List<Tool>>>
            get() = entries.groupBy { it.group }.toList()
    }
}
