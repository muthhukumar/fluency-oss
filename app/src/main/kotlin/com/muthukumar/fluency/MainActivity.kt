package com.muthukumar.fluency

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.muthukumar.fluency.nav.DeepLink
import com.muthukumar.fluency.nav.FluencyNav
import com.muthukumar.fluency.reminder.EnglishReminder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sefira's English UI is dark-first: light system-bar icons on a transparent bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        handleIntent(intent)
        // Alarms are cleared by force-stop, app updates and clock changes; restore on every launch.
        EnglishReminder.syncIfEnabled(this)
        setContent { EnglishRoot() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(FluencyNav.EXTRA_DAILY, false) == true) DeepLink.requestToday()
    }
}
