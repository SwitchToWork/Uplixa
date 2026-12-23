/**
 * Uplixa (C) 2026
 * Licensed under GPL-3.0
 */

package com.uplixam3e.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * A Pebble palette.
 *
 * A screen never asks for "white" or "black". It asks for a *card*, a *panel*, *ink*, *muted ink*
 * and a *hairline*, and the palette decides what those are. That is what lets the whole app change
 * room — eighteen rooms, in fact — without a single screen knowing which one it is in.
 */
@Immutable
data class PebblePal(
    val dark: Boolean,
    val bg: Color,
    val bgTop: Color,
    val card: Color,
    val panel: Color,
    val ink: Color,
    val muted: Color,
    val hair: Color,
    val chip: Color,
    val seg: Color,
    val accent: Color,
    val accentDeep: Color,
    val onAccent: Color,
    val soft: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
)

/** Every palette the picker offers, in display order. */
enum class PaletteId(
    val key: String,
    val label: String,
    val blurb: String,
) {
    SAGE("sage", "Sage", "Pebble's own green-grey room."),
    MONOCHROME("monochrome", "Monochrome", "Grey on grey, no colour at all."),
    CATPPUCCIN("catppuccin", "Catppuccin", "Soft pastels on a dark mocha."),
    TOKYO_NIGHT("tokyo_night", "Tokyo Night", "Neon blue after midnight."),
    DRACULA("dracula", "Dracula", "Purple dark with a pink accent."),
    GRUVBOX("gruvbox", "Gruvbox", "Warm retro amber and olive."),
    ROSE_PINE("rose_pine", "Rose Pine", "Dusty rose and pine."),
    EVERFOREST("everforest", "Everforest", "Forest greens on warm paper."),
    NORDIC_HORIZON("nordic_horizon", "Nordic", "Cool blue-grey northern light."),
    OCEAN_BLUE("ocean_blue", "Deep Ocean", "Deep blue water."),
    CYBERPUNK("cyberpunk", "Cyberpunk", "Yellow on black, high voltage."),
    CREAM_LIGHT("cream_light", "Cream Paper", "Warm paper with ink-black text."),
    CLAUDE("claude", "Claude", "Warm clay and cream."),
    SOLARIZED("solarized", "Solarized", "Low-contrast teal and sand."),
    KANAGAWA("kanagawa", "Kanagawa", "Ink-wash blues and waves."),
    TIDE("tide", "Tide", "Sea-glass greens."),
    GUNMETAL("gunmetal", "Gunmetal", "Steel greys with a cool accent."),
    COSMIC_VOID("cosmic_void", "Cosmic Void", "Near-black with violet."),
    DYNAMIC("dynamic", "Dynamic", "Colour taken from your wallpaper, by Android itself."),
    ;

    companion object {
        fun fromKey(key: String?): PaletteId = entries.firstOrNull { it.key == key } ?: SAGE
    }
}

/**
 * The palettes, authored once each: a light room, a dark room, and a true-black room for OLED
 * screens. The dark variants are not the light ones inverted — each keeps the hue its author chose.
 */
object UplixaPalettes {
    private val SageLight =
        PebblePal(dark = false, bg = Color(0xFFE9EDE2), bgTop = Color(0xFFEFF2E8), card = Color(0xFFFFFFFF), panel = Color(0xFFF2F5EA), ink = Color(0xFF1D2A17), muted = Color(0xFF5C6B55), hair = Color(0xFFE2E7D8), chip = Color(0xFFEFF2E8), seg = Color(0xFFE2E7D8), accent = Color(0xFF4C6B2F), accentDeep = Color(0xFF3F5A22), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFE3EAD6), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFB4402C))
    private val SageDark =
        PebblePal(dark = true, bg = Color(0xFF191C17), bgTop = Color(0xFF1E221B), card = Color(0xFF272B23), panel = Color(0xFF31352B), ink = Color(0xFFF1F3EC), muted = Color(0xFFAAB3A1), hair = Color(0xFF3A3F34), chip = Color(0xFF31352B), seg = Color(0xFF363A30), accent = Color(0xFFA8C97D), accentDeep = Color(0xFFC0DC97), onAccent = Color(0xFF1D2A17), soft = Color(0xFF37402C), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFE58469))
    private val SagePitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF12140F), panel = Color(0xFF1A1D14), ink = Color(0xFFF4F6EF), muted = Color(0xFFA9B2A2), hair = Color(0xFF24271D), chip = Color(0xFF1A1D14), seg = Color(0xFF20241A), accent = Color(0xFFB3D489), accentDeep = Color(0xFFCBE6A6), onAccent = Color(0xFF0B1206), soft = Color(0xFF1B2213), ok = Color(0xFFA6D677), warn = Color(0xFFEFC670), danger = Color(0xFFEE8C71))
    private val MonochromeLight =
        PebblePal(dark = false, bg = Color(0xFFFFFFFF), bgTop = Color(0xFFFFFFFF), card = Color(0xFFF2F2F2), panel = Color(0xFFF7F7F7), ink = Color(0xFF111111), muted = Color(0xFF575757), hair = Color(0xFFD2D2D2), chip = Color(0xFFF9F9F9), seg = Color(0xFFFCFCFC), accent = Color(0xFF202020), accentDeep = Color(0xFF1A1A1A), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFD7D7D7), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFA62B2B))
    private val MonochromeDark =
        PebblePal(dark = true, bg = Color(0xFF111111), bgTop = Color(0xFF1D1D1D), card = Color(0xFF1D1D1D), panel = Color(0xFF181818), ink = Color(0xFFF3F3F3), muted = Color(0xFFBCBCBC), hair = Color(0xFF3A3A3A), chip = Color(0xFF161616), seg = Color(0xFF141414), accent = Color(0xFFEEEEEE), accentDeep = Color(0xFFF2F2F2), onAccent = Color(0xFF111111), soft = Color(0xFF474747), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFE06C6C))
    private val MonochromePitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF101010), panel = Color(0xFF101010), ink = Color(0xFFF3F3F3), muted = Color(0xFFBCBCBC), hair = Color(0xFF2C2C2C), chip = Color(0xFF0E0E0E), seg = Color(0xFF0E0E0E), accent = Color(0xFFEEEEEE), accentDeep = Color(0xFFF2F2F2), onAccent = Color(0xFF111111), soft = Color(0xFF2E2E2E), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFE06C6C))
    private val CatppuccinLight =
        PebblePal(dark = false, bg = Color(0xFFEFF1F5), bgTop = Color(0xFFF0F2F5), card = Color(0xFFE6E9EF), panel = Color(0xFFEAECF2), ink = Color(0xFF4C4F69), muted = Color(0xFF6C6F85), hair = Color(0xFFBCC0CC), chip = Color(0xFFEBEDF2), seg = Color(0xFFEDEFF4), accent = Color(0xFF8839EF), accentDeep = Color(0xFF702FC4), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFDAD2EF), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFD20F39))
    private val CatppuccinDark =
        PebblePal(dark = true, bg = Color(0xFF11111B), bgTop = Color(0xFF1D1D26), card = Color(0xFF1E1E2E), panel = Color(0xFF191926), ink = Color(0xFFCDD6F4), muted = Color(0xFFA6ADC8), hair = Color(0xFF45475A), chip = Color(0xFF171724), seg = Color(0xFF141420), accent = Color(0xFFCBA6F7), accentDeep = Color(0xFFD6BAF9), onAccent = Color(0xFF1E1E2E), soft = Color(0xFF413956), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFF38BA8))
    private val CatppuccinPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF101019), panel = Color(0xFF101019), ink = Color(0xFFCDD6F4), muted = Color(0xFFA6ADC8), hair = Color(0xFF343544), chip = Color(0xFF0F0F17), seg = Color(0xFF0E0E16), accent = Color(0xFFCBA6F7), accentDeep = Color(0xFFD6BAF9), onAccent = Color(0xFF1E1E2E), soft = Color(0xFF2A2538), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFF38BA8))
    private val TokyoNightLight =
        PebblePal(dark = false, bg = Color(0xFFD5D6DB), bgTop = Color(0xFFD7D8DC), card = Color(0xFFCBCCD1), panel = Color(0xFFCFD0D5), ink = Color(0xFF343B58), muted = Color(0xFF596172), hair = Color(0xFFA8ABB5), chip = Color(0xFFD0D2D6), seg = Color(0xFFD2D4D8), accent = Color(0xFF34548A), accentDeep = Color(0xFF2B4571), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFB7BCC8), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFF8C4351))
    private val TokyoNightDark =
        PebblePal(dark = true, bg = Color(0xFF16161E), bgTop = Color(0xFF222229), card = Color(0xFF1F2335), panel = Color(0xFF1B1E2B), ink = Color(0xFFC0CAF5), muted = Color(0xFFA9B1D6), hair = Color(0xFF3B4261), chip = Color(0xFF1A1C28), seg = Color(0xFF181924), accent = Color(0xFF7AA2F7), accentDeep = Color(0xFF97B6F9), onAccent = Color(0xFF10121B), soft = Color(0xFF313C5C), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFF7768E))
    private val TokyoNightPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF11131D), panel = Color(0xFF12141C), ink = Color(0xFFC0CAF5), muted = Color(0xFFA9B1D6), hair = Color(0xFF2C3249), chip = Color(0xFF11121A), seg = Color(0xFF111219), accent = Color(0xFF7AA2F7), accentDeep = Color(0xFF97B6F9), onAccent = Color(0xFF10121B), soft = Color(0xFF20273C), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFF7768E))
    private val DraculaLight =
        PebblePal(dark = false, bg = Color(0xFFF8F7FB), bgTop = Color(0xFFF8F7FB), card = Color(0xFFECEAF2), panel = Color(0xFFF1EFF6), ink = Color(0xFF282A36), muted = Color(0xFF626473), hair = Color(0xFFCFCCD8), chip = Color(0xFFF3F1F7), seg = Color(0xFFF5F4F9), accent = Color(0xFF6D4AA2), accentDeep = Color(0xFF593D85), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFDBD5E8), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFC93654))
    private val DraculaDark =
        PebblePal(dark = true, bg = Color(0xFF21222C), bgTop = Color(0xFF2C2D37), card = Color(0xFF282A36), panel = Color(0xFF252732), ink = Color(0xFFF8F8F2), muted = Color(0xFFC5C8D4), hair = Color(0xFF44475A), chip = Color(0xFF242630), seg = Color(0xFF23242E), accent = Color(0xFFBD93F9), accentDeep = Color(0xFFCCABFA), onAccent = Color(0xFF282A36), soft = Color(0xFF463F5D), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFF5555))
    private val DraculaPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF16171E), panel = Color(0xFF181920), ink = Color(0xFFF8F8F2), muted = Color(0xFFC5C8D4), hair = Color(0xFF333544), chip = Color(0xFF17191F), seg = Color(0xFF181920), accent = Color(0xFFBD93F9), accentDeep = Color(0xFFCCABFA), onAccent = Color(0xFF282A36), soft = Color(0xFF2E293C), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFF5555))
    private val GruvboxLight =
        PebblePal(dark = false, bg = Color(0xFFFBF1C7), bgTop = Color(0xFFFBF2C9), card = Color(0xFFEBDBB2), panel = Color(0xFFF2E4BB), ink = Color(0xFF3C3836), muted = Color(0xFF665C54), hair = Color(0xFFD5C4A1), chip = Color(0xFFF4E7BE), seg = Color(0xFFF7ECC2), accent = Color(0xFFB57614), accentDeep = Color(0xFF946110), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFE4CE9D), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFCC241D))
    private val GruvboxDark =
        PebblePal(dark = true, bg = Color(0xFF1D2021), bgTop = Color(0xFF282B2C), card = Color(0xFF282828), panel = Color(0xFF232525), ink = Color(0xFFEBDBB2), muted = Color(0xFFBDAE93), hair = Color(0xFF504945), chip = Color(0xFF222424), seg = Color(0xFF202223), accent = Color(0xFFFABD2F), accentDeep = Color(0xFFFBCC5D), onAccent = Color(0xFF282828), soft = Color(0xFF524629), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFB4934))
    private val GruvboxPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF161616), panel = Color(0xFF171818), ink = Color(0xFFEBDBB2), muted = Color(0xFFBDAE93), hair = Color(0xFF3C3734), chip = Color(0xFF161717), seg = Color(0xFF161818), accent = Color(0xFFFABD2F), accentDeep = Color(0xFFFBCC5D), onAccent = Color(0xFF282828), soft = Color(0xFF352E1B), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFB4934))
    private val RosePineLight =
        PebblePal(dark = false, bg = Color(0xFFFAF4ED), bgTop = Color(0xFFFAF4EE), card = Color(0xFFF2E9E1), panel = Color(0xFFF5EEE6), ink = Color(0xFF575279), muted = Color(0xFF797593), hair = Color(0xFFCECACD), chip = Color(0xFFF6EFE8), seg = Color(0xFFF8F1EA), accent = Color(0xFF907AA9), accentDeep = Color(0xFF76648B), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFE5DBDA), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFB4637A))
    private val RosePineDark =
        PebblePal(dark = true, bg = Color(0xFF191724), bgTop = Color(0xFF24232F), card = Color(0xFF26233A), panel = Color(0xFF211E31), ink = Color(0xFFE0DEF4), muted = Color(0xFF908CAA), hair = Color(0xFF403D52), chip = Color(0xFF1F1C2E), seg = Color(0xFF1C1A2A), accent = Color(0xFFC4A7E7), accentDeep = Color(0xFFD1BAEC), onAccent = Color(0xFF191724), soft = Color(0xFF463D5D), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFEB6F92))
    private val RosePinePitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF151320), panel = Color(0xFF151420), ink = Color(0xFFE0DEF4), muted = Color(0xFF908CAA), hair = Color(0xFF302E3E), chip = Color(0xFF14121E), seg = Color(0xFF14121D), accent = Color(0xFFC4A7E7), accentDeep = Color(0xFFD1BAEC), onAccent = Color(0xFF191724), soft = Color(0xFF2E283C), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFEB6F92))
    private val EverforestLight =
        PebblePal(dark = false, bg = Color(0xFFFDF6E3), bgTop = Color(0xFFFDF6E4), card = Color(0xFFF4F0D9), panel = Color(0xFFF8F3DD), ink = Color(0xFF5C6A72), muted = Color(0xFF829181), hair = Color(0xFFD3CDB2), chip = Color(0xFFF9F3DE), seg = Color(0xFFFBF4E0), accent = Color(0xFF8DA101), accentDeep = Color(0xFF748401), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFE7E6BD), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFF85552))
    private val EverforestDark =
        PebblePal(dark = true, bg = Color(0xFF1E2326), bgTop = Color(0xFF292E31), card = Color(0xFF272E33), panel = Color(0xFF23292E), ink = Color(0xFFD3C6AA), muted = Color(0xFF9DA9A0), hair = Color(0xFF414B50), chip = Color(0xFF22282C), seg = Color(0xFF202629), accent = Color(0xFFA7C080), accentDeep = Color(0xFFBACE9C), onAccent = Color(0xFF1E2326), soft = Color(0xFF414B42), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFE67E80))
    private val EverforestPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF15191C), panel = Color(0xFF171B1E), ink = Color(0xFFD3C6AA), muted = Color(0xFF9DA9A0), hair = Color(0xFF31383C), chip = Color(0xFF161A1D), seg = Color(0xFF161B1D), accent = Color(0xFFA7C080), accentDeep = Color(0xFFBACE9C), onAccent = Color(0xFF1E2326), soft = Color(0xFF2A312B), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFE67E80))
    private val NordicHorizonLight =
        PebblePal(dark = false, bg = Color(0xFFECEFF4), bgTop = Color(0xFFEDF0F4), card = Color(0xFFE5E9F0), panel = Color(0xFFE8ECF2), ink = Color(0xFF2E3440), muted = Color(0xFF4C566A), hair = Color(0xFFC3CAD5), chip = Color(0xFFE9ECF2), seg = Color(0xFFEAEEF3), accent = Color(0xFF5E81AC), accentDeep = Color(0xFF4D6A8D), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFD3DBE7), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFBF616A))
    private val NordicHorizonDark =
        PebblePal(dark = true, bg = Color(0xFF242933), bgTop = Color(0xFF2F343D), card = Color(0xFF2E3440), panel = Color(0xFF2A2F3B), ink = Color(0xFFECEFF4), muted = Color(0xFFD8DEE9), hair = Color(0xFF4C566A), chip = Color(0xFF282E39), seg = Color(0xFF262C36), accent = Color(0xFF88C0D0), accentDeep = Color(0xFFA2CEDA), onAccent = Color(0xFF1F2933), soft = Color(0xFF40505D), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFBF616A))
    private val NordicHorizonPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF191D23), panel = Color(0xFF1B1F26), ink = Color(0xFFECEFF4), muted = Color(0xFFD8DEE9), hair = Color(0xFF394050), chip = Color(0xFF1A1E25), seg = Color(0xFF1B1F26), accent = Color(0xFF88C0D0), accentDeep = Color(0xFFA2CEDA), onAccent = Color(0xFF1F2933), soft = Color(0xFF2A343C), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFBF616A))
    private val OceanBlueLight =
        PebblePal(dark = false, bg = Color(0xFFF5FAFF), bgTop = Color(0xFFF5FAFF), card = Color(0xFFE6F0F9), panel = Color(0xFFECF4FC), ink = Color(0xFF0B2135), muted = Color(0xFF4A6072), hair = Color(0xFFBFD0DF), chip = Color(0xFFEEF6FC), seg = Color(0xFFF1F8FE), accent = Color(0xFF00629B), accentDeep = Color(0xFF00507F), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFC8DEED), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFBA1A1A))
    private val OceanBlueDark =
        PebblePal(dark = true, bg = Color(0xFF0A1929), bgTop = Color(0xFF162434), card = Color(0xFF132438), panel = Color(0xFF0F1F32), ink = Color(0xFFE3F2FD), muted = Color(0xFFA9C1D6), hair = Color(0xFF2A4058), chip = Color(0xFF0E1E30), seg = Color(0xFF0C1C2D), accent = Color(0xFF4FB3E8), accentDeep = Color(0xFF76C4ED), onAccent = Color(0xFF00253A), soft = Color(0xFF1F415B), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val OceanBluePitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF0A141F), panel = Color(0xFF0A1420), ink = Color(0xFFE3F2FD), muted = Color(0xFFA9C1D6), hair = Color(0xFF203042), chip = Color(0xFF09141F), seg = Color(0xFF081420), accent = Color(0xFF4FB3E8), accentDeep = Color(0xFF76C4ED), onAccent = Color(0xFF00253A), soft = Color(0xFF142A3B), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val CyberpunkLight =
        PebblePal(dark = false, bg = Color(0xFFFFF7FE), bgTop = Color(0xFFFFF7FE), card = Color(0xFFF6E9F7), panel = Color(0xFFFAEFFA), ink = Color(0xFF24102A), muted = Color(0xFF66506B), hair = Color(0xFFDCC5DF), chip = Color(0xFFFBF1FB), seg = Color(0xFFFDF4FC), accent = Color(0xFFA3008F), accentDeep = Color(0xFF860075), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFEBCBE9), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFBA1A1A))
    private val CyberpunkDark =
        PebblePal(dark = true, bg = Color(0xFF0D001A), bgTop = Color(0xFF190D25), card = Color(0xFF1A0A2E), panel = Color(0xFF150626), ink = Color(0xFFF2E6FF), muted = Color(0xFFC4B0DD), hair = Color(0xFF3D2A5A), chip = Color(0xFF130423), seg = Color(0xFF10021F), accent = Color(0xFFFF4DF0), accentDeep = Color(0xFFFF74F3), onAccent = Color(0xFF2B0029), soft = Color(0xFF481755), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFF5C8A))
    private val CyberpunkPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF0E0619), panel = Color(0xFF0E0419), ink = Color(0xFFF2E6FF), muted = Color(0xFFC4B0DD), hair = Color(0xFF2E2044), chip = Color(0xFF0C0317), seg = Color(0xFF0B0116), accent = Color(0xFFFF4DF0), accentDeep = Color(0xFFFF74F3), onAccent = Color(0xFF2B0029), soft = Color(0xFF2F0F37), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFF5C8A))
    private val CreamLightLight =
        PebblePal(dark = false, bg = Color(0xFFFFFBF0), bgTop = Color(0xFFFFFBF1), card = Color(0xFFF5F5DC), panel = Color(0xFFF9F8E4), ink = Color(0xFF3E2723), muted = Color(0xFF6D5C52), hair = Color(0xFFDCD3BD), chip = Color(0xFFFAF8E7), seg = Color(0xFFFCFAEB), accent = Color(0xFF7F6157), accentDeep = Color(0xFF685047), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFE6E2CB), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFB3261E))
    private val CreamLightDark =
        PebblePal(dark = true, bg = Color(0xFF1A1712), bgTop = Color(0xFF25231E), card = Color(0xFF25211A), panel = Color(0xFF201D17), ink = Color(0xFFF1EBDF), muted = Color(0xFFCFC4B3), hair = Color(0xFF4A4336), chip = Color(0xFF1F1C16), seg = Color(0xFF1D1A14), accent = Color(0xFFD7B7A8), accentDeep = Color(0xFFE0C7BB), onAccent = Color(0xFF3B2620), soft = Color(0xFF493F36), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val CreamLightPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF14120E), panel = Color(0xFF15130F), ink = Color(0xFFF1EBDF), muted = Color(0xFFCFC4B3), hair = Color(0xFF383228), chip = Color(0xFF14120E), seg = Color(0xFF14120E), accent = Color(0xFFD7B7A8), accentDeep = Color(0xFFE0C7BB), onAccent = Color(0xFF3B2620), soft = Color(0xFF2F2923), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val ClaudeLight =
        PebblePal(dark = false, bg = Color(0xFFF7F4EF), bgTop = Color(0xFFF7F4F0), card = Color(0xFFECE7DF), panel = Color(0xFFF1ECE6), ink = Color(0xFF2F2926), muted = Color(0xFF6B605B), hair = Color(0xFFD2C9C0), chip = Color(0xFFF2EEE8), seg = Color(0xFFF4F1EB), accent = Color(0xFFC15F3C), accentDeep = Color(0xFF9E4E31), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFE6D5CA), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFB3261E))
    private val ClaudeDark =
        PebblePal(dark = true, bg = Color(0xFF1D1B19), bgTop = Color(0xFF282624), card = Color(0xFF282522), panel = Color(0xFF23211E), ink = Color(0xFFEEE9E5), muted = Color(0xFFC8BEB8), hair = Color(0xFF4B4541), chip = Color(0xFF22201D), seg = Color(0xFF201E1B), accent = Color(0xFFE07A58), accentDeep = Color(0xFFE7977D), onAccent = Color(0xFF2B1510), soft = Color(0xFF4D362D), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val ClaudePitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF161413), panel = Color(0xFF171514), ink = Color(0xFFEEE9E5), muted = Color(0xFFC8BEB8), hair = Color(0xFF383431), chip = Color(0xFF161513), seg = Color(0xFF161513), accent = Color(0xFFE07A58), accentDeep = Color(0xFFE7977D), onAccent = Color(0xFF2B1510), soft = Color(0xFF32231D), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val SolarizedLight =
        PebblePal(dark = false, bg = Color(0xFFFDF6E3), bgTop = Color(0xFFFDF6E4), card = Color(0xFFEEE8D5), panel = Color(0xFFF4EEDB), ink = Color(0xFF586E75), muted = Color(0xFF657B83), hair = Color(0xFFD6CFB8), chip = Color(0xFFF6F0DD), seg = Color(0xFFF9F2E0), accent = Color(0xFF268BD2), accentDeep = Color(0xFF1F72AC), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFD4DCD5), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFDC322F))
    private val SolarizedDark =
        PebblePal(dark = true, bg = Color(0xFF002B36), bgTop = Color(0xFF0D3640), card = Color(0xFF073642), panel = Color(0xFF04313D), ink = Color(0xFFEEE8D5), muted = Color(0xFF93A1A1), hair = Color(0xFF335963), chip = Color(0xFF03303B), seg = Color(0xFF022E39), accent = Color(0xFF2AA198), accentDeep = Color(0xFF59B6AF), onAccent = Color(0xFF002B36), soft = Color(0xFF0E4B53), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFDC322F))
    private val SolarizedPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF041E24), panel = Color(0xFF032028), ink = Color(0xFFEEE8D5), muted = Color(0xFF93A1A1), hair = Color(0xFF26434A), chip = Color(0xFF021F26), seg = Color(0xFF012028), accent = Color(0xFF2AA198), accentDeep = Color(0xFF59B6AF), onAccent = Color(0xFF002B36), soft = Color(0xFF093136), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFDC322F))
    private val KanagawaLight =
        PebblePal(dark = false, bg = Color(0xFFF2ECDC), bgTop = Color(0xFFF3EDDD), card = Color(0xFFE7DFCF), panel = Color(0xFFECE4D4), ink = Color(0xFF36322B), muted = Color(0xFF6F685B), hair = Color(0xFFC5BAA5), chip = Color(0xFFEDE6D6), seg = Color(0xFFEFE9D9), accent = Color(0xFF6F5C2F), accentDeep = Color(0xFF5B4B27), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFD7CEBA), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFC34043))
    private val KanagawaDark =
        PebblePal(dark = true, bg = Color(0xFF1F1F28), bgTop = Color(0xFF2A2A33), card = Color(0xFF2A2A37), panel = Color(0xFF252531), ink = Color(0xFFDCD7BA), muted = Color(0xFFC8C093), hair = Color(0xFF54546D), chip = Color(0xFF24242F), seg = Color(0xFF22222C), accent = Color(0xFFE6C384), accentDeep = Color(0xFFECD09F), onAccent = Color(0xFF282727), soft = Color(0xFF504946), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFE46876))
    private val KanagawaPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF17171E), panel = Color(0xFF181820), ink = Color(0xFFDCD7BA), muted = Color(0xFFC8C093), hair = Color(0xFF3F3F52), chip = Color(0xFF17171F), seg = Color(0xFF18181F), accent = Color(0xFFE6C384), accentDeep = Color(0xFFECD09F), onAccent = Color(0xFF282727), soft = Color(0xFF342F2E), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFE46876))
    private val TideLight =
        PebblePal(dark = false, bg = Color(0xFFF4FBFB), bgTop = Color(0xFFF4FBFB), card = Color(0xFFE5F1F1), panel = Color(0xFFEBF5F5), ink = Color(0xFF183638), muted = Color(0xFF587173), hair = Color(0xFFBFD1D1), chip = Color(0xFFEDF6F6), seg = Color(0xFFF0F8F8), accent = Color(0xFF247F83), accentDeep = Color(0xFF1E686B), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFCCE2E3), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFBA1A1A))
    private val TideDark =
        PebblePal(dark = true, bg = Color(0xFF101A1C), bgTop = Color(0xFF1C2527), card = Color(0xFF182529), panel = Color(0xFF152024), ink = Color(0xFFDCE8E8), muted = Color(0xFFAABBBB), hair = Color(0xFF34474B), chip = Color(0xFF141F22), seg = Color(0xFF121D1F), accent = Color(0xFF78C6C5), accentDeep = Color(0xFF96D3D2), onAccent = Color(0xFF093737), soft = Color(0xFF2B4548), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val TidePitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF0D1417), panel = Color(0xFF0E1517), ink = Color(0xFFDCE8E8), muted = Color(0xFFAABBBB), hair = Color(0xFF273538), chip = Color(0xFF0D1416), seg = Color(0xFF0D1416), accent = Color(0xFF78C6C5), accentDeep = Color(0xFF96D3D2), onAccent = Color(0xFF093737), soft = Color(0xFF1C2D2F), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFFB4AB))
    private val GunmetalLight =
        PebblePal(dark = false, bg = Color(0xFFF7F9FA), bgTop = Color(0xFFF7F9FA), card = Color(0xFFECEFF1), panel = Color(0xFFF1F3F5), ink = Color(0xFF1C2429), muted = Color(0xFF546E7A), hair = Color(0xFFCFD8DC), chip = Color(0xFFF2F4F6), seg = Color(0xFFF4F6F8), accent = Color(0xFF455A64), accentDeep = Color(0xFF394A52), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFD6DCDF), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFB3261E))
    private val GunmetalDark =
        PebblePal(dark = true, bg = Color(0xFF0F1216), bgTop = Color(0xFF1B1E22), card = Color(0xFF1A1F26), panel = Color(0xFF151A1F), ink = Color(0xFFECEFF1), muted = Color(0xFFB0BEC5), hair = Color(0xFF37424C), chip = Color(0xFF14181D), seg = Color(0xFF12151A), accent = Color(0xFF90A4AE), accentDeep = Color(0xFFA8B8C0), onAccent = Color(0xFF11181D), soft = Color(0xFF323A41), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFEF9A9A))
    private val GunmetalPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF0E1115), panel = Color(0xFF0E1114), ink = Color(0xFFECEFF1), muted = Color(0xFFB0BEC5), hair = Color(0xFF293239), chip = Color(0xFF0D1013), seg = Color(0xFF0D0F12), accent = Color(0xFF90A4AE), accentDeep = Color(0xFFA8B8C0), onAccent = Color(0xFF11181D), soft = Color(0xFF20262A), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFEF9A9A))
    private val CosmicVoidLight =
        PebblePal(dark = false, bg = Color(0xFFFBF9FF), bgTop = Color(0xFFFBF9FF), card = Color(0xFFF0ECFB), panel = Color(0xFFF5F1FD), ink = Color(0xFF1B1726), muted = Color(0xFF5B5470), hair = Color(0xFFD6CFE6), chip = Color(0xFFF6F3FD), seg = Color(0xFFF8F6FE), accent = Color(0xFF5B2DE0), accentDeep = Color(0xFF4B25B8), onAccent = Color(0xFFFFFFFF), soft = Color(0xFFDDD3F7), ok = Color(0xFF4C7A2B), warn = Color(0xFFC08A1E), danger = Color(0xFFB3261E))
    private val CosmicVoidDark =
        PebblePal(dark = true, bg = Color(0xFF050505), bgTop = Color(0xFF121212), card = Color(0xFF121212), panel = Color(0xFF0D0D0D), ink = Color(0xFFE8E3F5), muted = Color(0xFFB9B0CC), hair = Color(0xFF2E2A38), chip = Color(0xFF0B0B0B), seg = Color(0xFF080808), accent = Color(0xFFA384FF), accentDeep = Color(0xFFB79FFF), onAccent = Color(0xFF1A0059), soft = Color(0xFF2F2941), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFF8A80))
    private val CosmicVoidPitch =
        PebblePal(dark = true, bg = Color(0xFF000000), bgTop = Color(0xFF050505), card = Color(0xFF0A0A0A), panel = Color(0xFF080808), ink = Color(0xFFE8E3F5), muted = Color(0xFFB9B0CC), hair = Color(0xFF22202A), chip = Color(0xFF070707), seg = Color(0xFF060606), accent = Color(0xFFA384FF), accentDeep = Color(0xFFB79FFF), onAccent = Color(0xFF1A0059), soft = Color(0xFF1F1B2A), ok = Color(0xFF9ACB6B), warn = Color(0xFFE6BC63), danger = Color(0xFFFF8A80))

    private val lights: Map<PaletteId, PebblePal> =
        mapOf(
            PaletteId.SAGE to SageLight,
            PaletteId.MONOCHROME to MonochromeLight,
            PaletteId.CATPPUCCIN to CatppuccinLight,
            PaletteId.TOKYO_NIGHT to TokyoNightLight,
            PaletteId.DRACULA to DraculaLight,
            PaletteId.GRUVBOX to GruvboxLight,
            PaletteId.ROSE_PINE to RosePineLight,
            PaletteId.EVERFOREST to EverforestLight,
            PaletteId.NORDIC_HORIZON to NordicHorizonLight,
            PaletteId.OCEAN_BLUE to OceanBlueLight,
            PaletteId.CYBERPUNK to CyberpunkLight,
            PaletteId.CREAM_LIGHT to CreamLightLight,
            PaletteId.CLAUDE to ClaudeLight,
            PaletteId.SOLARIZED to SolarizedLight,
            PaletteId.KANAGAWA to KanagawaLight,
            PaletteId.TIDE to TideLight,
            PaletteId.GUNMETAL to GunmetalLight,
            PaletteId.COSMIC_VOID to CosmicVoidLight,
        )

    private val darks: Map<PaletteId, PebblePal> =
        mapOf(
            PaletteId.SAGE to SageDark,
            PaletteId.MONOCHROME to MonochromeDark,
            PaletteId.CATPPUCCIN to CatppuccinDark,
            PaletteId.TOKYO_NIGHT to TokyoNightDark,
            PaletteId.DRACULA to DraculaDark,
            PaletteId.GRUVBOX to GruvboxDark,
            PaletteId.ROSE_PINE to RosePineDark,
            PaletteId.EVERFOREST to EverforestDark,
            PaletteId.NORDIC_HORIZON to NordicHorizonDark,
            PaletteId.OCEAN_BLUE to OceanBlueDark,
            PaletteId.CYBERPUNK to CyberpunkDark,
            PaletteId.CREAM_LIGHT to CreamLightDark,
            PaletteId.CLAUDE to ClaudeDark,
            PaletteId.SOLARIZED to SolarizedDark,
            PaletteId.KANAGAWA to KanagawaDark,
            PaletteId.TIDE to TideDark,
            PaletteId.GUNMETAL to GunmetalDark,
            PaletteId.COSMIC_VOID to CosmicVoidDark,
        )

    private val pitches: Map<PaletteId, PebblePal> =
        mapOf(
            PaletteId.SAGE to SagePitch,
            PaletteId.MONOCHROME to MonochromePitch,
            PaletteId.CATPPUCCIN to CatppuccinPitch,
            PaletteId.TOKYO_NIGHT to TokyoNightPitch,
            PaletteId.DRACULA to DraculaPitch,
            PaletteId.GRUVBOX to GruvboxPitch,
            PaletteId.ROSE_PINE to RosePinePitch,
            PaletteId.EVERFOREST to EverforestPitch,
            PaletteId.NORDIC_HORIZON to NordicHorizonPitch,
            PaletteId.OCEAN_BLUE to OceanBluePitch,
            PaletteId.CYBERPUNK to CyberpunkPitch,
            PaletteId.CREAM_LIGHT to CreamLightPitch,
            PaletteId.CLAUDE to ClaudePitch,
            PaletteId.SOLARIZED to SolarizedPitch,
            PaletteId.KANAGAWA to KanagawaPitch,
            PaletteId.TIDE to TidePitch,
            PaletteId.GUNMETAL to GunmetalPitch,
            PaletteId.COSMIC_VOID to CosmicVoidPitch,
        )

    /** The room for [id] at the current mode. [pitchBlack] only means anything in the dark room. */
    fun forPalette(
        id: PaletteId,
        dark: Boolean,
        pitchBlack: Boolean = false,
    ): PebblePal =
        when {
            dark && pitchBlack -> pitches[id] ?: SagePitch
            dark -> darks[id] ?: SageDark
            else -> lights[id] ?: SageLight
        }

    /**
     * The room with its accent replaced.
     *
     * Only the accent moves, plus a whisper of it through the page: at 0% the controls change and
     * the room does not, which reads as broken; at 18% every card went olive and stopped being
     * Pebble's. Ten to twelve per cent does both.
     */
    fun tinted(base: PebblePal, accent: Color): PebblePal {
        val mix = if (base.dark) 0.12f else 0.10f
        val surface = if (base.dark) lerp(base.card, accent, mix) else lerp(base.card, accent, mix * 0.5f)
        return base.copy(
            accent = accent,
            accentDeep = if (base.dark) lerp(accent, Color.White, 0.22f) else lerp(accent, Color.Black, 0.18f),
            onAccent = readableOn(accent),
            soft = if (base.dark) lerp(accent, base.bg, 0.72f) else lerp(accent, base.card, 0.80f),
            card = surface,
            panel = lerp(base.panel, surface, 0.55f),
            chip = lerp(base.chip, surface, 0.55f),
            seg = lerp(base.seg, surface, 0.55f),
            bg = lerp(base.bg, accent, mix * 0.45f),
            bgTop = lerp(base.bgTop, accent, mix * 0.6f),
            hair = lerp(base.hair, accent, mix * 1.4f),
        )
    }

    /** Pebble roles read back out of a Material scheme, for anything drawn outside the app's rooms. */
    fun fromScheme(scheme: ColorScheme): PebblePal {
        val dark = scheme.background.luminance() < 0.5f
        val base = forPalette(PaletteId.SAGE, dark)
        return base.copy(
            dark = dark,
            bg = scheme.background,
            bgTop = scheme.background,
            card = scheme.surface,
            panel = scheme.surfaceVariant,
            ink = scheme.onSurface,
            muted = scheme.onSurfaceVariant,
            hair = scheme.outline,
            accent = scheme.primary,
            onAccent = scheme.onPrimary,
            danger = scheme.error,
        )
    }

    /** "#RRGGBB" to a Color, or null when it is not one. */
    fun hex(value: String?): Color? {
        val clean = value?.trim()?.removePrefix("#") ?: return null
        if (clean.length != 6) return null
        val n = clean.toLongOrNull(16) ?: return null
        return Color(0xFF000000 or n)
    }

    private fun readableOn(color: Color): Color =
        if (color.luminance() > 0.45f) Color(0xFF1D2A17) else Color(0xFFF6F7F2)
}

/** The palette in force. Handed down once per page, so every control under it agrees. */
val LocalPebblePal = staticCompositionLocalOf { UplixaPalettes.forPalette(PaletteId.SAGE, dark = false) }

@Composable
fun ProvidePebblePal(
    pal: PebblePal,
    content: @Composable () -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(LocalPebblePal provides pal, content = content)
}

/** The palette a composable is drawn in. */
val pebble: PebblePal
    @Composable get() = LocalPebblePal.current
