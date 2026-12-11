package io.legado.app.ui.main.bookshelf.style3.cover

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import io.legado.app.help.config.AppConfig
import io.legado.app.help.glide.BlurTransformation
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.ui.compose.theme.deriveGeneratedCoverColor

/**
 * Loads a book cover through Legado's existing Glide + OkHttpModelLoader pipeline
 * (preserving sourceOrigin headers & local EPUB covers), falling back to a clean
 * generated initial tile ("書名首字＋同色系派生色塊") whenever the book has no cover.
 */
@Composable
fun LegadoBookCoverThumbnail(
    bookName: String,
    coverUrl: String?,
    sourceOrigin: String?,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberLegadoCoverBitmap(
        coverUrl = coverUrl,
        sourceOrigin = sourceOrigin,
        targetWidthPx = 160,
        targetHeightPx = 224,
        blurRadius = 0,
    )

    val isDark = AppConfig.isNightTheme || isSystemInDarkTheme()
    val primary = MaterialTheme.colorScheme.primary
    val fallbackBg = remember(bookName, primary, isDark) {
        deriveGeneratedCoverColor(bookName, primary, isDark)
    }
    val initialChar = remember(bookName) {
        bookName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "書"
    }

    Box(
        modifier = modifier.background(fallbackBg),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = bookName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initialChar,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                ),
                color = if (isDark) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                },
            )
        }
    }
}

/**
 * Low-chroma, blurred and darkened cover backdrop used exclusively by the single
 * Mini-Player Continue-Reading Hero Card.
 */
@Composable
fun HeroBlurredCoverBackground(
    bookName: String,
    coverUrl: String?,
    sourceOrigin: String?,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberLegadoCoverBitmap(
        coverUrl = coverUrl,
        sourceOrigin = sourceOrigin,
        targetWidthPx = 240,
        targetHeightPx = 160,
        blurRadius = 18,
    )
    val primary = MaterialTheme.colorScheme.primary
    val fallbackDark = remember(bookName, primary) {
        deriveGeneratedCoverColor(bookName, primary, isDark = true)
    }
    val desaturateFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.55f) })
    }

    Box(modifier = modifier.background(fallbackDark)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = desaturateFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // High-contrast dark veil ensuring white typography stays crisp on any cover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.72f),
                        0.65f to Color.Black.copy(alpha = 0.56f),
                        1.0f to Color.Black.copy(alpha = 0.44f),
                    ),
                ),
        )
    }
}

@Composable
private fun rememberLegadoCoverBitmap(
    coverUrl: String?,
    sourceOrigin: String?,
    targetWidthPx: Int,
    targetHeightPx: Int,
    blurRadius: Int,
): ImageBitmap? {
    val context = LocalContext.current
    var imageBitmap by remember(coverUrl, sourceOrigin, blurRadius) {
        mutableStateOf<ImageBitmap?>(null)
    }

    DisposableEffect(context, coverUrl, sourceOrigin, blurRadius) {
        if (coverUrl.isNullOrBlank() || AppConfig.useDefaultCover) {
            imageBitmap = null
            onDispose { }
        } else {
            val target = object : CustomTarget<Drawable>(targetWidthPx, targetHeightPx) {
                override fun onResourceReady(
                    resource: Drawable,
                    transition: Transition<in Drawable>?,
                ) {
                    val width = resource.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(targetWidthPx)
                        ?: targetWidthPx
                    val height = resource.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(targetHeightPx)
                        ?: targetHeightPx
                    imageBitmap = runCatching {
                        resource.toBitmap(width = width, height = height).asImageBitmap()
                    }.getOrNull()
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    imageBitmap = null
                }

                override fun onLoadFailed(errorDrawable: Drawable?) {
                    imageBitmap = null
                }
            }

            var options = RequestOptions()
            if (!sourceOrigin.isNullOrBlank()) {
                options = options.set(OkHttpModelLoader.sourceOriginOption, sourceOrigin)
            }
            var request = ImageLoader.load(context, coverUrl)
                .apply(options)
                .centerCrop()
            if (blurRadius > 0) {
                request = request.transform(BlurTransformation(blurRadius))
            }
            request.into(target)

            onDispose {
                runCatching { Glide.with(context).clear(target) }
            }
        }
    }

    return imageBitmap
}
