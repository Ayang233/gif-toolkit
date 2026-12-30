package com.ayang.giftoolkit.data

import android.content.Context
import com.ayang.giftoolkit.BackAnimation
import com.ayang.giftoolkit.ThemeMode

/**
 * 外观设置的持久层。
 *
 * 之前这些开关只活在 `AppState` 里（`remember {}`），进程一死就回到默认值 ——
 * 用户看到的现象是「设置完退出重进就失效」。这里用 SharedPreferences 落盘，
 * 启动时同步读取，改动即写。
 *
 * 只存纯外观开关（主题模式 / 动态取色 / AMOLED / 玻璃 / 平滑圆角 / 预测性返回），
 * 不放业务数据；没有引入 DataStore 是为了不额外拉协程/序列化依赖。
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("gifhelper_settings", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = prefs.getString(KEY_THEME, null)
            ?.let { saved -> ThemeMode.entries.firstOrNull { it.name == saved } }
            ?: ThemeMode.System
        set(value) {
            prefs.edit().putString(KEY_THEME, value.name).apply()
        }

    /**
     * 动态取色默认**关闭**。
     *
     * 打开后整套配色会从壁纸重新生成，观感更接近 Material You —— 主色变成青绿/紫，
     * `surface` 与 `surfaceContainer` 还会被映射成同一个值，卡片于是糊进页面背景。
     * Miuix 的本体是静态色（主色 #3482FF、页面 #F7F7F7、卡片纯白），
     * 所以默认走 Miuix 原生配色，想要 Monet 的用户可以在设置里自己开。
     */
    var monetEnabled: Boolean
        get() = prefs.getBoolean(KEY_MONET, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MONET, value).apply()
        }

    /**
     * 玻璃材质开关：顶栏与底栏是否采样背景做模糊。
     *
     * 1.2 开发期间这里一度是三档枚举（玻璃 / 轻玻璃 / 实色），后来按参考实现收敛成开关 ——
     * 中间档属于库的内部渲染路径，不该暴露给用户。旧的两种存法都做一次性映射：
     * `surface_tier=Glass` 或更早的 `glass_enabled=true` 都视为开。
     */
    var glassEnabled: Boolean
        get() {
            prefs.getString(KEY_TIER, null)?.let { return it == TIER_GLASS }
            return prefs.getBoolean(KEY_GLASS, true)
        }
        set(value) {
            prefs.edit().putBoolean(KEY_GLASS, value).apply()
        }

    /** AMOLED 纯黑：深色模式下页面底用纯黑，省电且和 HyperOS 的 AMOLED 开关一致。 */
    var amoledEnabled: Boolean
        get() = prefs.getBoolean(KEY_AMOLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AMOLED, value).apply()
        }

    /**
     * 平滑圆角（squircle）：开启时卡片、弹层等走连续曲率圆角，关闭后退回正圆弧。
     *
     * 与玻璃开关分开存储 —— 这是 miuix-skills `theme.md` 的要求（「Persist smoothCorners and
     * blurEnabled separately」），也是官方 `ThemeSettingsPage` 把两个开关分两行摆的原因：
     * 关掉模糊不等于关掉超圆角，两者由 `LocalSquircleEnabled` 与 `LocalGlassEnabled` 各自控制。
     */
    var squircleEnabled: Boolean
        get() = prefs.getBoolean(KEY_SQUIRCLE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SQUIRCLE, value).apply()
        }

    var backAnimation: BackAnimation
        get() = prefs.getString(KEY_BACK_ANIM, null)
            ?.let { saved -> BackAnimation.entries.firstOrNull { it.name == saved } }
            ?: BackAnimation.Miuix
        set(value) {
            prefs.edit().putString(KEY_BACK_ANIM, value.name).apply()
        }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_MONET = "monet_enabled"
        const val KEY_AMOLED = "amoled_enabled"
        const val KEY_SQUIRCLE = "squircle_enabled"
        const val KEY_BACK_ANIM = "back_animation"
        const val KEY_TIER = "surface_tier"
        /** 枚举档位时代的取值，只用于迁移。 */
        const val TIER_GLASS = "Glass"
        /** 布尔开关（1.1 与本版都用它），是当前真正的存储键。 */
        const val KEY_GLASS = "glass_enabled"
    }
}
