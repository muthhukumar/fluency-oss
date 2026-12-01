package com.muthukumar.fluency.nav

import android.content.Context
import android.content.Intent
import com.muthukumar.fluency.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Standalone replacement for the Sefira shell's deep-link helper (notification taps). */
object FluencyNav {
    const val EXTRA_DAILY = "com.muthukumar.fluency.DAILY"

    fun open(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_DAILY, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

/** A notification tap should land on Today, not on whatever screen the app was left on. */
object DeepLink {
    private val _openToday = MutableStateFlow(false)
    val openToday: StateFlow<Boolean> = _openToday.asStateFlow()

    fun requestToday() { _openToday.value = true }
    fun consume() { _openToday.value = false }
}
