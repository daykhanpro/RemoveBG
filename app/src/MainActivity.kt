package com.fonayyr.app

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF121212.toInt()))
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { App() }
        }
    }
}

fun Modifier.checker(cell: Float = 24f): Modifier = this.clipToBounds().drawBehind {
    val cols = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    for (i in 0 until rows) for (j in 0 until cols) {
        val c = if ((i + j) % 2 == 0) Color(0xFF3A3A3A) else Color(0xFF2A2A2A)
        drawRect(c, Offset(j * cell, i * cell), Size(cell, cell))
    }
}

private val palette = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFE53935, 0xFF1E88E5, 0xFF43A047, 0xFFFDD835, 0xFF8E24AA
).map { it.toInt() }

@Composable
fun App() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var cut by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showOriginal by remember { mutableStateOf(false) }
    var bgColor by remember { mutableStateOf<Int?>(null) }
    var bgImage by remember { mutableStateOf<Bitmap?>(null) }
    val segmenter = remember { lazy { Segmenter(ctx.applicationContext) } }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            cut = null
            showOriginal = false
            try {
                val bmp = withContext(Dispatchers.IO) { loadBitmap(ctx, uri) }
                original = bmp
                cut = withContext(Dispatchers.Default) { segmenter.value.cutout(bmp) }
            } catch (e: Throwable) {
                Toast.makeText(ctx, "Sawlik: ${e.message}", Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            try {
                bgImage = withContext(Dispatchers.IO) { loadBitmap(ctx, uri, 1600) }
                bgColor = null
            } catch (e: Throwable) {
                Toast.makeText(ctx, "Sawlik: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val result = remember(cut, bgColor, bgImage) { cut?.let { composite(it, bgColor, bgImage) } }
    val shown = if (showOriginal) original else result
    val imgReq = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Fon Ayyr", style = MaterialTheme.typography.headlineSmall, color = Color.White)

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .checker(),
            contentAlignment = Alignment.Center
        ) {
            if (shown != null) {
                Image(
                    bitmap = shown.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(8.dp)
                )
            } else if (!busy) {
                Text("Surat saylan", color = Color.LightGray)
            }
            if (busy) CircularProgressIndicator()
        }

        if (cut != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = showOriginal, onClick = { showOriginal = true }, label = { Text("Asyl") })
                FilterChip(selected = !showOriginal, onClick = { showOriginal = false }, label = { Text("Netije") })
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Fon:", color = Color.White)
                val none = bgColor == null && bgImage == null
                Box(
                    Modifier.size(36.dp).clip(CircleShape).checker(10f)
                        .border(if (none) 3.dp else 1.dp, if (none) Color.White else Color.Gray, CircleShape)
                        .clickable { bgColor = null; bgImage = null }
                )
                palette.forEach { c ->
                    val sel = bgColor == c
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                            .border(if (sel) 3.dp else 1.dp, if (sel) Color(0xFF6C5CE7) else Color.Gray, CircleShape)
                            .clickable { bgColor = c; bgImage = null }
                    )
                }
            }
            OutlinedButton(onClick = { pickBg.launch(imgReq) }, modifier = Modifier.fillMaxWidth()) {
                Text("Surat fon sayla")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { pickPhoto.launch(imgReq) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                Text("Surat sayla")
            }
            Button(
                onClick = {
                    val r = result ?: return@Button
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { saveToGallery(ctx, r) }
                        Toast.makeText(
                            ctx,
                            if (ok) "Saklandy: Pictures/FonAyyr" else "Saklap bolmady",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                enabled = result != null && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("Sakla (PNG)") }
        }
    }
}
