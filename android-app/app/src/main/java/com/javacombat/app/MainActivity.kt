package com.javacombat.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.javacombat.app.ui.app.AppViewModel
import com.javacombat.app.ui.app.JavaCombatApp
import com.javacombat.app.ui.theme.JavaCombatTheme

class MainActivity : ComponentActivity() {
    private lateinit var appViewModel: AppViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        appViewModel = AppViewModel.create(applicationContext)

        setContent {
            JavaCombatTheme {
                JavaCombatApp(appViewModel)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::appViewModel.isInitialized) {
            appViewModel.sound.release()
        }
    }
}
