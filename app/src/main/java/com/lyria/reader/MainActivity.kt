package com.lyria.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lyria.reader.ui.LyriaRoot
import com.lyria.reader.ui.theme.LyriaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as LyriaApp).container
        setContent {
            LyriaTheme {
                LyriaRoot(container)
            }
        }
    }
}
