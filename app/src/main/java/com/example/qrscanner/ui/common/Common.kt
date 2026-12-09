package com.example.qrscanner.ui.common

import com.example.qrscanner.imaging.ImageCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.qrscanner.data.library.PageEntity
import com.example.qrscanner.imaging.PageRenderer
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import android.text.format.DateUtils

/** Renders a page (with its turn and crop) off the main thread. */
@Composable
fun PageImage(
    page: PageEntity,
    maxSide: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val key = ImageCache.key(page.imagePath, maxSide, page.rotation, page.quad)
    val image by produceState(ImageCache.peek(key)?.asImageBitmap(), key) {
        value = withContext(ImageCache.loader) {
            ImageCache.get(key, page.imagePath) { PageRenderer.render(page, maxSide, lowColour = maxSide <= THUMB_MAX) }
        }?.asImageBitmap()
    }
    FileImage(image, modifier, contentScale, spinner = maxSide > THUMB_MAX)
}

/** Loads an image file off the main thread. */
@Composable
fun PathImage(path: String, maxSide: Int, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit) {
    val key = ImageCache.key(path, maxSide)
    val image by produceState(ImageCache.peek(key)?.asImageBitmap(), key) {
        value = withContext(ImageCache.loader) {
            ImageCache.get(key, path) { PageRenderer.decode(path, maxSide, lowColour = maxSide <= THUMB_MAX) }
        }?.asImageBitmap()
    }
    FileImage(image, modifier, contentScale, spinner = maxSide > THUMB_MAX)
}

/** Pictures this size or smaller are list thumbnails: 16-bit colour and no spinner. */
private const val THUMB_MAX = 640

@Composable
private fun FileImage(image: ImageBitmap?, modifier: Modifier, contentScale: ContentScale, spinner: Boolean) {
    if (image != null) {
        Image(image, contentDescription = null, modifier = modifier, contentScale = contentScale)
    } else {
        // Thumbnails load in a blink; a spinner in every tile of a list would just keep the screen busy
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            if (spinner) CircularProgressIndicator(Modifier.fillMaxSize(0.3f), strokeWidth = 2.dp)
        }
    }
}

fun friendlyTime(millis: Long): String {
    val now = System.currentTimeMillis()
    return if (now - millis < DateUtils.DAY_IN_MILLIS * 2) {
        DateUtils.getRelativeTimeSpanString(millis, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
    } else {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
    }
}
