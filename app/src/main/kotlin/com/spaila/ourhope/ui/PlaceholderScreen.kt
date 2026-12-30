package com.spaila.ourhope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PlaceholderScreen(title: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BasicText(title, style = TextStyle(color = Color(0xFFFFB6D9), fontSize = 32.sp))
        BasicText("Not built yet. Nothing is saved here.", style = TextStyle(color = Color.White, fontSize = 16.sp))
        BasicText(
            "← Back home",
            modifier = Modifier.padding(top = 24.dp).background(Color(0xFFD94F8C))
                .clickable(onClick = onBack).padding(horizontal = 20.dp, vertical = 12.dp),
            style = TextStyle(color = Color.White, fontSize = 18.sp)
        )
    }
}
