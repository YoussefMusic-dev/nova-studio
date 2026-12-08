package com.nova.studio

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            remember { Ui.load(applicationContext); Unit }
            val rtl = Ui.lang == Lang.Ar
            val dark = Ui.dark
            CompositionLocalProvider(
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                MaterialTheme(
                    colorScheme = if (dark) darkColorScheme() else lightColorScheme()
                ) {
                    Surface(modifier = Modifier.fillMaxSize(), color = Ui.colors.bg) {
                        NovaRoot()
                    }
                }
            }
        }
    }
}

private fun previewOf(full: Bitmap): Bitmap {
    val scale = min(1f, 1600f / max(full.width, full.height).toFloat())
    return if (scale < 1f) {
        Bitmap.createScaledBitmap(
            full,
            max(1, (full.width * scale).roundToInt()),
            max(1, (full.height * scale).roundToInt()),
            true
        )
    } else {
        full
    }
}

@Composable
fun NovaRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editor by remember { mutableStateOf<EditorVm?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var projects by remember { mutableStateOf<List<ProjectInfo>>(emptyList()) }
    var pendingExport by remember { mutableStateOf<String?>(null) }

    val createDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val id = pendingExport
        pendingExport = null
        if (uri != null && id != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ProjectStore.exportFile(context, id, out)
                        }
                    }
                } catch (t: Throwable) {
                    error = Ui.t("تصدير المشروع فشل: ", "Exporting the project failed: ") + (t.message ?: t.javaClass.simpleName)
                }
            }
        }
    }

    val collagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                loading = true
                error = null
                try {
                    val built = withContext(Dispatchers.IO) {
                        val bmps = uris.take(9).mapNotNull { u ->
                            try { ImageIo.load(context, u, ImageIo.MAX_SIDE) } catch (t: Throwable) { null }
                        }
                        Collage.build(bmps)
                    }
                    editor = EditorVm(
                        context.applicationContext, built.first, previewOf(built.first),
                        null, null, Ui.t("كولاج", "Collage"), GeoState(), null, built.second, built.third
                    )
                } catch (t: Throwable) {
                    error = Ui.t("الكولاج فشل: ", "The collage failed: ") + (t.message ?: t.javaClass.simpleName)
                } finally {
                    loading = false
                }
            }
        }
    }

    val importDoc = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                loading = true
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            ProjectStore.importFile(context, input)
                        }
                    }
                    projects = withContext(Dispatchers.IO) { ProjectStore.list(context) }
                } catch (t: Throwable) {
                    error = Ui.t("استيراد المشروع فشل: ", "Importing the project failed: ") + (t.message ?: t.javaClass.simpleName)
                } finally {
                    loading = false
                }
            }
        }
    }

    LaunchedEffect(editor) {
        projects = withContext(Dispatchers.IO) { ProjectStore.list(context) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            loading = true
            error = null
            scope.launch {
                try {
                    val pair = withContext(Dispatchers.IO) {
                        val full = ImageIo.load(context, uri, ImageIo.MAX_SIDE)
                        full to previewOf(full)
                    }
                    editor = EditorVm(context.applicationContext, pair.first, pair.second, uri)
                } catch (t: Throwable) {
                    error = Ui.t("مش قادر أفتح الصورة: ", "Cannot open the photo: ") + (t.message ?: t.javaClass.simpleName)
                } finally {
                    loading = false
                }
            }
        }
    }

    var captureUri by remember { mutableStateOf<Uri?>(null) }
    val capture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = captureUri
        if (ok && uri != null) {
            loading = true
            error = null
            scope.launch {
                try {
                    val pair = withContext(Dispatchers.IO) {
                        val full = ImageIo.load(context, uri, ImageIo.MAX_SIDE)
                        Capture.prune(context)
                        full to previewOf(full)
                    }
                    editor = EditorVm(context.applicationContext, pair.first, pair.second, uri)
                } catch (t: Throwable) {
                    error = Ui.t("مش قادر أفتح الصورة: ", "Cannot open the photo: ") + (t.message ?: t.javaClass.simpleName)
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
            onCapture = {
                val uri = Capture.newImageUri(context)
                captureUri = uri
                capture.launch(uri)
            },
            loading = loading,
            error = error,
            projects = projects,
            onOpen = { info ->
                loading = true
                error = null
                scope.launch {
                    try {
                        val loaded = withContext(Dispatchers.IO) {
                            val p = ProjectStore.load(context, info.id)
                            Triple(p, previewOf(p.bitmap), p.name)
                        }
                        editor = EditorVm(
                            context.applicationContext,
                            loaded.first.bitmap,
                            loaded.second,
                            null,
                            info.id,
                            loaded.third,
                            loaded.first.geo,
                            loaded.first.adjust,
                            loaded.first.layers,
                            loaded.first.layerBitmaps,
                            loaded.first.layerMasks,
                            loaded.first.groups,
                            loaded.first.effectId,
                            loaded.first.effectAmount
                        )
                    } catch (t: Throwable) {
                        error = Ui.t("مش قادر أفتح المشروع: ", "Cannot open the project: ") + (t.message ?: t.javaClass.simpleName)
                    } finally {
                        loading = false
                    }
                }
            },
            onTemplate = { tpl ->
                val pair = Design.build(tpl)
                editor = EditorVm(
                    context.applicationContext, pair.first, previewOf(pair.first),
                    null, null, tpl.label, GeoState(), null, pair.second
                )
            },
            onCanvas = { preset ->
                val bg = Design.blank(preset.w, preset.h)
                editor = EditorVm(
                    context.applicationContext, bg, previewOf(bg),
                    null, null, preset.label, GeoState(), null
                )
            },
            onImport = { importDoc.launch("*/*") },
            onToggleTheme = { Ui.setDark(context, !Ui.dark) },
            onToggleLang = { Ui.setLang(context, if (Ui.lang == Lang.Ar) Lang.En else Lang.Ar) },
            onCollage = { collagePicker.launch("image/*") },
            onExport = { info -> pendingExport = info.id; createDoc.launch(info.name + ".nova") },
            onDelete = { info ->
                scope.launch {
                    withContext(Dispatchers.IO) { ProjectStore.delete(context, info.id) }
                    projects = withContext(Dispatchers.IO) { ProjectStore.list(context) }
                }
            }
        )
    } else {
        EditorScreen(current, onClose = { editor = null })
    }
}

@Composable
private fun HomeScreen(
    onTemplate: (Template) -> Unit,
    onCanvas: (CanvasPreset) -> Unit,
    onPick: () -> Unit,
    onCapture: () -> Unit,
    onImport: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLang: () -> Unit,
    onCollage: () -> Unit,
    onExport: (ProjectInfo) -> Unit,
    loading: Boolean,
    error: String?,
    projects: List<ProjectInfo>,
    onOpen: (ProjectInfo) -> Unit,
    onDelete: (ProjectInfo) -> Unit
) {
    var templateCat by remember { mutableStateOf("الكل") }
    Column(
        Modifier.fillMaxSize().background(Bg).padding(horizontal = 22.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = CardColor, shape = RoundedCornerShape(50), modifier = Modifier.clickable { onToggleLang() }) {
                Text(
                    if (Ui.lang == Lang.Ar) "EN" else "ع",
                    color = TextMain, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(color = CardColor, shape = RoundedCornerShape(50), modifier = Modifier.clickable { onToggleTheme() }) {
                Text(
                    if (Ui.dark) "☀" else "🌙",
                    color = TextMain, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("NOVA Studio", color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            Ui.t("استوديو صور وتصميم، شغّال أوفلاين بالكامل", "A photo and design studio, fully offline"),
            color = TextDim, fontSize = 14.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Surface(
            color = Accent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.clickable(enabled = !loading) { onPick() }
        ) {
            Text(
                Ui.t("افتح صورة من المعرض", "Open a photo from the gallery"),
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 15.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            color = CardColor, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.clickable(enabled = !loading) { onCapture() }
        ) {
            Text(
                Ui.t("التقاط صورة بالكاميرا", "Take a photo"), color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            color = CardColor, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.clickable(enabled = !loading) { onCollage() }
        ) {
            Text(
                Ui.t("كولاج من صور", "Collage from photos"), color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { onImport() }) {
            Text(Ui.t("استيراد مشروع (.nova)", "Import a project (.nova)"), color = TextDim, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            Ui.t("قوالب", "Templates"), color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Design.categories.forEach { cat ->
                val on = cat == templateCat
                Surface(
                    color = if (on) Accent else CardColor,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable { templateCat = cat }
                ) {
                    Text(
                        cat, color = if (on) Color.White else TextDim, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(Design.inCategory(templateCat), key = { it.id }) { tpl ->
                TemplateCard(tpl) { onTemplate(tpl) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            Ui.t("لوحة فاضية", "Blank canvas"), color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Design.canvases.forEach { c ->
                Surface(
                    color = CardColor, shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable { onCanvas(c) }
                ) {
                    Text(
                        c.label, color = TextMain, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
        if (loading) {
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(color = Accent)
        }
        if (error != null) {
            Spacer(Modifier.height(14.dp))
            Text(error, color = Color(0xFFFF8A8A), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        if (projects.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                Ui.t("مشاريعي", "My projects"), color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start
            )
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                projects.forEach { info ->
                    ProjectRow(info, onOpen, onDelete, onExport)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            Ui.t("النسخة الأولى: فتح صورة، قص وتدوير، منظور، سطوع وتباين وتشبع وحرارة و HSL ومنحنيات، حدة ووضوح وبلور، فلاتر، تراجع، حفظ مشروع، وتصدير PNG أو JPG أو WEBP بمقاس الأصل.", "Photo editing, layers, text, templates, collage and drawing, all offline. Export PNG, JPG or WEBP at the source resolution."),
            color = TextDim, fontSize = 11.sp, textAlign = TextAlign.Center
        )
    }
}

/** A template card that shows the real rendered result, not a placeholder. */
@Composable
private fun TemplateCard(tpl: Template, onClick: () -> Unit) {
    val thumb by androidx.compose.runtime.produceState<Bitmap?>(null, tpl.id) {
        value = withContext(Dispatchers.Default) {
            try {
                val built = Design.build(tpl)
                val targetW = 96
                val targetH = max(1, (targetW.toFloat() * tpl.h / tpl.w).toInt())
                val small = Bitmap.createScaledBitmap(built.first, targetW, targetH, true)
                val items = built.second.map { d ->
                    Triple(d, TextRender.toBitmap(d, small.width), null as IntArray?)
                }
                Renderer.applyLayers(small, items)
            } catch (t: Throwable) {
                null
            }
        }
    }
    Surface(
        color = CardColor, shape = RoundedCornerShape(12.dp),
        modifier = Modifier.clickable { onClick() }
    ) {
        Column(Modifier.padding(6.dp)) {
            val bmp = thumb
            if (bmp != null) {
                androidx.compose.foundation.Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = tpl.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(112.dp).width(96.dp)
                )
            } else {
                Box(Modifier.height(112.dp).width(96.dp).background(Color(0xFF26262E)))
            }
            Text(tpl.label, color = TextMain, fontSize = 12.sp, maxLines = 1,
                modifier = Modifier.padding(top = 6.dp, start = 2.dp))
            Text("${tpl.w}×${tpl.h}", color = TextDim, fontSize = 10.sp,
                modifier = Modifier.padding(start = 2.dp))
        }
    }
}

@Composable
private fun ProjectRow(
    info: ProjectInfo,
    onOpen: (ProjectInfo) -> Unit,
    onDelete: (ProjectInfo) -> Unit,
    onExport: (ProjectInfo) -> Unit
) {
    val stamp = remember(info.modified) {
        SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(info.modified))
    }
    Surface(color = CardColor, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).clickable { onOpen(info) }) {
                Text(info.name, color = TextMain, fontSize = 14.sp, maxLines = 1)
                Text(
                    "${info.width} × ${info.height} · $stamp",
                    color = TextDim, fontSize = 11.sp
                )
            }
            Text(
                Ui.t("تصدير", "Export"), color = TextDim, fontSize = 12.sp,
                modifier = Modifier.clickable { onExport(info) }.padding(8.dp)
            )
            Text(
                Ui.t("حذف", "Delete"), color = Color(0xFFFF8A8A), fontSize = 12.sp,
                modifier = Modifier.clickable { onDelete(info) }.padding(8.dp)
            )
        }
    }
}
