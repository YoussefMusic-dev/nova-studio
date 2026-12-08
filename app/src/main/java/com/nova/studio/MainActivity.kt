package com.nova.studio

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        NovaRoot()
                    }
                }
            }
        }
    }
}

@Composable
fun NovaRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editor by remember { mutableStateOf<EditorVm?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            loading = true
            error = null
            scope.launch {
                try {
                    val loaded = withContext(Dispatchers.IO) {
                        val full = ImageIo.load(context, uri, ImageIo.MAX_SIDE)
                        val scale = min(1f, 1600f / max(full.width, full.height).toFloat())
                        val preview = if (scale < 1f) {
                            Bitmap.createScaledBitmap(
                                full,
                                max(1, (full.width * scale).roundToInt()),
                                max(1, (full.height * scale).roundToInt()),
                                true
                            )
                        } else {
                            full
                        }
                        full to preview
                    }
                    editor = EditorVm(context.applicationContext, loaded.first, loaded.second)
                } catch (t: Throwable) {
                    error = "مش قادر أفتح الصورة: " + (t.message ?: t.javaClass.simpleName)
                } finally {
                    loading = false
                }
            }
        }
    }

    val current = editor
    if (current == null) {
        HomeScreen(
            onPick = { picker.launch("image/*") },
            loading = loading,
            error = error
        )
    } else {
        EditorScreen(current, onClose = { editor = null })
    }
}

@Composable
private fun HomeScreen(onPick: () -> Unit, loading: Boolean, error: String?) {
    Column(
        Modifier.fillMaxSize().background(Bg).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("NOVA Studio", color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "استوديو صور وتصميم، شغّال أوفلاين بالكامل",
            color = TextDim, fontSize = 14.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Surface(
            color = Accent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.clickable(enabled = !loading) { onPick() }
        ) {
            Text(
                "افتح صورة من المعرض",
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 15.dp)
            )
        }
        if (loading) {
            Spacer(Modifier.height(22.dp))
            CircularProgressIndicator(color = Accent)
        }
        if (error != null) {
            Spacer(Modifier.height(18.dp))
            Text(error, color = Color(0xFFFF8A8A), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(32.dp))
        Text(
            "النسخة الأولى: فتح صورة، قص وتدوير، سطوع وتباين وتشبع وحرارة و HSL، فلاتر، وتصدير PNG أو JPG أو WEBP بمقاس الأصل.",
            color = TextDim, fontSize = 12.sp, textAlign = TextAlign.Center
        )
    }
}
