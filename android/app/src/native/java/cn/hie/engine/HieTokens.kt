package cn.hie.engine

/**
 * Unified Xiaomi HyperOS 4 Soft-Glass x Apple iOS 26 Liquid Glass design tokens.
 * Enforces airy light-mode translucency (never harsh black slabs on light themes),
 * crisp luminous specular rims, and consistent geometry across Android & PC.
 */
data class HiePalette(
    val dark: Boolean,
    val bgTop: Int,
    val bgBottom: Int,
    val surface: Int,
    val surfaceSubtle: Int,
    val surfaceBorder: Int,
    val glassFillTop: Int,
    val glassFillMid: Int,
    val glassFillBot: Int,
    val specularRimTop: Int,
    val specularRimBot: Int,
    val mistTopColors: IntArray,
    val mistBotColors: IntArray,
    val morphRimColor: Int,
    val morphScrimColor: Int,
    val prismTint: Int,
    val accent: Int,
    val ink: Int,
    val sub: Int,
    val scrim: Int,
) {
    companion object {
        const val CARD_RADIUS_DP = 22f
        const val PILL_RADIUS_DP = 99f
        const val SHEET_RADIUS_DP = 28f
        const val SOFT_GLASS_BLUR_SOFT_DP = 10f
        const val SOFT_GLASS_BLUR_DEEP_DP = 22f
        const val DOCK_BLUR_DP = 16f
        const val LENS_BLUR_DP = 5.5f
        const val BACKDROP_DOWNSCALE = 0.40f
        const val RECEDE_SCALE = 0.935f

        val LIGHT = HiePalette(
            dark = false,
            bgTop = 0xFFE6F0FB.toInt(),
            bgBottom = 0xFFF5F8FD.toInt(),
            surface = 0xF8FFFFFF.toInt(),
            surfaceSubtle = 0xCCF2F7FF.toInt(),
            surfaceBorder = 0x1F183B66,
            glassFillTop = 0x9EFFFFFF.toInt(),
            glassFillMid = 0x70F4F9FF,
            glassFillBot = 0x86EDF4FC.toInt(),
            specularRimTop = 0xEEFFFFFF.toInt(),
            specularRimBot = 0x8EB8D8FF.toInt(),
            mistTopColors = intArrayOf(0xE8E4F0FF.toInt(), 0xB8EAF3FF.toInt(), 0x38EEF6FF, 0x00EEF6FF),
            mistBotColors = intArrayOf(0x00F3F8FF, 0x42F0F6FF, 0xC2EEF5FF.toInt(), 0xEEF1F7FF.toInt()),
            morphRimColor = 0xDDFFFFFF.toInt(),
            morphScrimColor = 0x260E2038,
            prismTint = 0x3064D2FF,
            accent = 0xFF1E67E6.toInt(),
            ink = 0xFF11233B.toInt(),
            sub = 0xFF566B86.toInt(),
            scrim = 0x550C1B33,
        )

        val DARK = HiePalette(
            dark = true,
            bgTop = 0xFF0A1220.toInt(),
            bgBottom = 0xFF0F1B30.toInt(),
            surface = 0xEE17243A.toInt(),
            surfaceSubtle = 0xB8101C30.toInt(),
            surfaceBorder = 0x24FFFFFF,
            glassFillTop = 0x621A2B45,
            glassFillMid = 0x46111F35,
            glassFillBot = 0x580E192D,
            specularRimTop = 0x6AFFFFFF,
            specularRimBot = 0x38FFFFFF,
            mistTopColors = intArrayOf(0xEB0B1526.toInt(), 0xB50D182C.toInt(), 0x380F1C32, 0x000F1C32),
            mistBotColors = intArrayOf(0x000A1322, 0x400B1424, 0xC00A1322.toInt(), 0xEE09111F.toInt()),
            morphRimColor = 0x55FFFFFF,
            morphScrimColor = 0x6602060F,
            prismTint = 0x3864D2FF,
            accent = 0xFF3E8AFF.toInt(),
            ink = 0xFFEBF3FF.toInt(),
            sub = 0xFF91A7C4.toInt(),
            scrim = 0x8A030712.toInt(),
        )

        fun of(dark: Boolean): HiePalette = if (dark) DARK else LIGHT
    }
}

/**
 * Named optical glass material presets unified across Android & Web.
 * Enforces the `refractionRatio >= 2.0` visibility rule so Liquid Glass refraction stays legible.
 */
enum class HieGlassMaterial(
    val blurDp: Float,
    val saturation: Float,
    val refractionRatio: Float,
    val tintAlphaLight: Float,
    val tintAlphaDark: Float,
) {
    ULTRA_THIN(blurDp = 8.0f, saturation = 1.25f, refractionRatio = 2.5f, tintAlphaLight = 0.36f, tintAlphaDark = 0.28f),
    REGULAR(blurDp = 16.0f, saturation = 1.44f, refractionRatio = 2.5f, tintAlphaLight = 0.58f, tintAlphaDark = 0.42f),
    CLEAR_LIQUID(blurDp = 5.5f, saturation = 1.56f, refractionRatio = 2.8f, tintAlphaLight = 0.22f, tintAlphaDark = 0.18f),
    THICK(blurDp = 24.0f, saturation = 1.32f, refractionRatio = 2.0f, tintAlphaLight = 0.78f, tintAlphaDark = 0.62f),
}
