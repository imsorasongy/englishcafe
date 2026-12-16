package com.englishroad.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import org.json.JSONObject

/**
 * 단어 그림. assets/wordpics/map.json(단어 id → 그림 이름)과 assets/wordpics/<이름>.webp.
 * 니혼고로드와 같이 쓰는 공용 그림 모음에서 가져옴.
 */
object WordPics {
    @Volatile private var map: Map<String, String>? = null
    private val cache = LruCache<String, ImageBitmap>(60)

    fun ids(context: Context): Map<String, String> = map ?: synchronized(this) {
        map ?: runCatching {
            val o = JSONObject(context.assets.open("wordpics/map.json").bufferedReader().readText())
            o.keys().asSequence().associateWith { o.getString(it) }
        }.getOrDefault(emptyMap()).also { map = it }
    }

    fun bitmap(context: Context, wordId: String): ImageBitmap? {
        val name = ids(context)[wordId] ?: return null
        cache.get(name)?.let { return it }
        return runCatching {
            context.assets.open("wordpics/$name.webp").use { BitmapFactory.decodeStream(it) }.asImageBitmap()
        }.getOrNull()?.also { cache.put(name, it) }
    }
}

/** 단어 그림 하나. 그림이 없으면 아무것도 안 그리고 false. */
@Composable
fun WordPic(wordId: String, size: Dp, modifier: Modifier = Modifier): Boolean {
    val context = LocalContext.current
    val bmp = remember(wordId) { WordPics.bitmap(context, wordId) } ?: return false
    Image(bmp, null, modifier.size(size))
    return true
}
