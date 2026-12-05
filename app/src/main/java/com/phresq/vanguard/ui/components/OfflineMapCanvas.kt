package com.phresq.vanguard.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.unit.dp
import com.phresq.vanguard.data.geo.OfflineMap
import kotlinx.coroutines.launch

/** Real offline vector map — no tiles, no internet, no server. */
@Composable
fun OfflineMapCanvas(context: Context, modifier: Modifier = Modifier) {
    var shapes by remember { mutableStateOf<List<OfflineMap.Shape>>(emptyList()) }
    var boundsCache by remember { mutableStateOf<FloatArray?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { scope.launch { shapes = OfflineMap.load(context); boundsCache = OfflineMap.bounds() } }

    Canvas(modifier.fillMaxWidth().height(260.dp)) {
        if (shapes.isEmpty()) return@Canvas
        val (minLon, maxLon, minLat, maxLat) = boundsCache ?: OfflineMap.bounds().also { boundsCache = it }
        val sx = size.width / (maxLon - minLon).coerceAtLeast(0.01f)
        val sy = size.height / (maxLat - minLat).coerceAtLeast(0.01f)
        shapes.forEach { sh ->
            sh.rings.forEach { ring ->
                val path = Path()
                ring.forEachIndexed { i, (lon, lat) ->
                    val x = (lon - minLon) * sx
                    val y = size.height - (lat - minLat) * sy
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, Color(0xFF0B3D6E))
                drawPath(path, Color(0xFF4FC3F7), style = Stroke(width = 0.6f))
            }
        }
    }
}
