// S2 Step 1C：封面加载（Glide 4.16.0，用户拍板全项目统一 Glide；不自己写 Bitmap 缓存）
package io.legado.app.shelf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val COVER_TARGET_W = 480
private const val COVER_TARGET_H = 640

/**
 * 本地 epub 封面（`Book.coverUrl` = `externalFiles/covers/{md5}.jpg`）→ Compose ImageBitmap。
 *
 * - 走 Glide（磁盘/内存缓存 + 降采样），在 IO 线程同步取；文件不存在/解码失败返回 null
 *   → 调用方渲染渐变 + 首字水印兜底（txt 书本来就没有封面）。
 * - key = path：同一本书重组不重复解码；离开组合 Glide 缓存仍生效。
 */
@Composable
internal fun rememberShelfCover(path: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        bitmap = null
        if (path.isNullOrBlank()) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.exists()) return@runCatching null
                Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(file)
                    .submit(COVER_TARGET_W, COVER_TARGET_H)
                    .get()
                    .asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}
