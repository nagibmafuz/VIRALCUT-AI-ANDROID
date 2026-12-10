package com.viralcut.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.viralcut.ai.core.designsystem.theme.ViralCutTheme
import com.viralcut.ai.navigation.ViralCutAppShell
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ViralCutTheme {
                ViralCutAppShell()
            }
        }
    }
}
