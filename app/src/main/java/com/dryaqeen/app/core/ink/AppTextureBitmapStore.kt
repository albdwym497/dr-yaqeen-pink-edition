package com.dryaqeen.app.core.ink

import android.graphics.Bitmap
import androidx.ink.brush.TextureBitmapStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reactive TextureBitmapStore for AndroidX Ink 1.0.0.
 * Observing [generation] lets Compose recreate CanvasStrokeRenderer and InProgressStrokes
 * caches safely whenever textures are registered dynamically.
 */
@Singleton
class AppTextureBitmapStore @Inject constructor() : TextureBitmapStore {
    private val bitmaps = mutableMapOf<String, Bitmap>()
    private val _generation = MutableStateFlow(0)
    val generation: StateFlow<Int> = _generation.asStateFlow()

    override operator fun get(clientTextureId: String): Bitmap? = bitmaps[clientTextureId]

    fun registerTexture(textureId: String, bitmap: Bitmap) {
        bitmaps[textureId] = bitmap
        _generation.update { it + 1 }
    }
}
