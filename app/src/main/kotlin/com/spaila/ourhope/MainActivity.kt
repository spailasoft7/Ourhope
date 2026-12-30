package com.spaila.ourhope

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.spaila.ourhope.model.Screen
import com.spaila.ourhope.ui.HomeRoom
import com.spaila.ourhope.ui.PlaceholderScreen

class MainActivity : ComponentActivity() {
    // Hide the status and navigation bars; a swipe from the edge shows them briefly
    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    override fun onStart() {
        super.onStart()
        com.spaila.ourhope.audio.Music.start(this)
    }

    override fun onStop() {
        com.spaila.ourhope.audio.Music.stop()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        // Draw into the camera notch area too
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContent {
            var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
            val goHome = { screen = Screen.HOME }
            BackHandler(enabled = screen != Screen.HOME, onBack = goHome)
            // Android's own file picker, so no storage permission is needed
            val picker = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
            ) { uri -> if (uri != null) com.spaila.ourhope.audio.Music.choose(this@MainActivity, uri) }

            Box(
                Modifier.fillMaxSize().background(Color(0xFFFFB8D7))
            ) {
                if (screen == Screen.HOME) HomeRoom(onOpen = { screen = it }, onPickSong = { picker.launch(arrayOf("audio/*")) })
                else if (screen == Screen.JOURNAL) com.spaila.ourhope.ui.JournalScreen(goHome)
                else if (screen == Screen.SURPRISES) com.spaila.ourhope.ui.SurpriseScreen(goHome)
                else if (screen == Screen.GALLERY) com.spaila.ourhope.ui.GalleryScreen(goHome)
                else if (screen == Screen.LOOK_FORWARD) com.spaila.ourhope.ui.LookForwardScreen(goHome)
                else PlaceholderScreen(screen.title, goHome)
            }
        }
    }
}
