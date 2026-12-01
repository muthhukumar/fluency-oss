package com.muthukumar.fluency.design

import androidx.compose.ui.graphics.Color

/**
 * The one Sefira palette. Every module draws from these tokens so the whole app
 * reads as a single product: a deep ink background, layered slate surfaces and a
 * small set of saturated accents used for meaning (focus, rest, success, danger…).
 */
object Sefira {
    // Surfaces (darkest → lightest)
    val Bg = Color(0xFF0D0E14)
    val Surface = Color(0xFF161821)
    val SurfaceHigh = Color(0xFF20232F)
    val SurfaceHighest = Color(0xFF2A2E3C)
    val Outline = Color(0xFF2F3345)
    val OutlineStrong = Color(0xFF454A60)

    // Text
    val Text = Color(0xFFECEDF4)
    val TextDim = Color(0xFFA2A6BB)
    val TextMuted = Color(0xFF6C7088)

    // Brand
    val Primary = Color(0xFF8B7CFF)
    val OnPrimary = Color(0xFF14102E)

    // Accents
    val Violet = Primary
    val Teal = Color(0xFF4DD7C0)
    val Sky = Color(0xFF5AB4FF)
    val Amber = Color(0xFFFFB84D)
    val Rose = Color(0xFFFF6B8B)
    val Coral = Color(0xFFFF8266)
    val Flame = Color(0xFFFF8A3D)
    val Green = Color(0xFF5BE38A)
    val Red = Color(0xFFFF5C6C)
    val Pink = Color(0xFFF472B6)
    val Lime = Color(0xFFB5E550)
    val Gold = Color(0xFFD4B26A)
    val Sage = Color(0xFF8DB89A)
    val Yellow = Color(0xFFFFD84D)
    val Ocean = Color(0xFF6FB7C9)

    // Semantics
    val Success = Green
    val Warning = Amber
    val Danger = Red
    val Info = Sky
}

/** Accent colour of each module, used on the hub, in headers and as the module's primary. */
enum class ModuleAccent(val color: Color) {
    Focus(Sefira.Coral),
    Brain(Sefira.Violet),
    Library(Sefira.Teal),
    Facts(Sefira.Amber),
    Subs(Sefira.Pink),
    Device(Sefira.Sky),
    Releases(Sefira.Green),
    Ledger(Sefira.Gold),
    Notes(Sefira.Lime),
    English(Sefira.Flame),
    Sweep(Sefira.Rose),
    Shake(Sefira.Yellow),
    Flashcards(Sefira.Sage),
    Think(Sefira.Ocean),
}
