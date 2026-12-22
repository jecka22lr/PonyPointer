package com.austinauyeung.nyuma.c9.settings.ui

import org.ponydroidos.t.Tr.tr
import com.austinauyeung.nyuma.c9.R

import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import android.webkit.MimeTypeMap
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.UUID

/** What each key already does while the standard cursor is on ("" = nothing). */
fun cursorReservedKeys(scheme: ControlScheme): Map<Int, String> =
    when (scheme) {
        ControlScheme.STANDARD -> {
            mapOf(
                    KeyEvent.KEYCODE_1 to tr(R.string.zoom_out),
                    KeyEvent.KEYCODE_2 to tr(R.string.scroll_up),
                    KeyEvent.KEYCODE_3 to tr(R.string.zoom_in),
                    KeyEvent.KEYCODE_4 to tr(R.string.scroll_left),
                    KeyEvent.KEYCODE_5 to tr(R.string.cursor_select_and_double_tap),
                    KeyEvent.KEYCODE_6 to tr(R.string.scroll_right),
                    KeyEvent.KEYCODE_7 to "",
                    KeyEvent.KEYCODE_8 to tr(R.string.scroll_down),
                    KeyEvent.KEYCODE_9 to "",
                    KeyEvent.KEYCODE_STAR to "",
                    KeyEvent.KEYCODE_0 to "",
                    KeyEvent.KEYCODE_POUND to "",
                    KeyEvent.KEYCODE_DPAD_UP to tr(R.string.cursor_up),
                    KeyEvent.KEYCODE_DPAD_DOWN to tr(R.string.cursor_down),
                    KeyEvent.KEYCODE_DPAD_LEFT to tr(R.string.cursor_left),
                    KeyEvent.KEYCODE_DPAD_RIGHT to tr(R.string.cursor_right),
                    KeyEvent.KEYCODE_DPAD_CENTER to tr(R.string.cursor_select_and_double_tap),
                )
        }

        ControlScheme.SWAPPED -> {
            mapOf(
                    KeyEvent.KEYCODE_1 to tr(R.string.zoom_out),
                    KeyEvent.KEYCODE_2 to tr(R.string.cursor_up),
                    KeyEvent.KEYCODE_3 to tr(R.string.zoom_in),
                    KeyEvent.KEYCODE_4 to tr(R.string.cursor_left),
                    KeyEvent.KEYCODE_5 to tr(R.string.cursor_select_and_double_tap),
                    KeyEvent.KEYCODE_6 to tr(R.string.cursor_right),
                    KeyEvent.KEYCODE_7 to "",
                    KeyEvent.KEYCODE_8 to tr(R.string.cursor_down),
                    KeyEvent.KEYCODE_9 to "",
                    KeyEvent.KEYCODE_STAR to "",
                    KeyEvent.KEYCODE_0 to "",
                    KeyEvent.KEYCODE_POUND to "",
                    KeyEvent.KEYCODE_DPAD_UP to tr(R.string.scroll_up),
                    KeyEvent.KEYCODE_DPAD_DOWN to tr(R.string.scroll_down),
                    KeyEvent.KEYCODE_DPAD_LEFT to tr(R.string.scroll_left),
                    KeyEvent.KEYCODE_DPAD_RIGHT to tr(R.string.scroll_right),
                    KeyEvent.KEYCODE_DPAD_CENTER to "",
                )
        }

        ControlScheme.DPAD_TOGGLE -> {
            mapOf(
                    KeyEvent.KEYCODE_1 to tr(R.string.zoom_out),
                    KeyEvent.KEYCODE_2 to "",
                    KeyEvent.KEYCODE_3 to tr(R.string.zoom_in),
                    KeyEvent.KEYCODE_4 to "",
                    KeyEvent.KEYCODE_5 to tr(R.string.cursor_select_and_double_tap),
                    KeyEvent.KEYCODE_6 to "",
                    KeyEvent.KEYCODE_7 to "",
                    KeyEvent.KEYCODE_8 to "",
                    KeyEvent.KEYCODE_9 to "",
                    KeyEvent.KEYCODE_STAR to "",
                    KeyEvent.KEYCODE_0 to "",
                    KeyEvent.KEYCODE_POUND to "",
                    KeyEvent.KEYCODE_DPAD_UP to tr(R.string.cursor_up_and_scroll_up),
                    KeyEvent.KEYCODE_DPAD_DOWN to tr(R.string.cursor_down_and_scroll_down),
                    KeyEvent.KEYCODE_DPAD_LEFT to tr(R.string.cursor_left_and_scroll_left),
                    KeyEvent.KEYCODE_DPAD_RIGHT to tr(R.string.cursor_right_and_scroll_right),
                    KeyEvent.KEYCODE_DPAD_CENTER to tr(R.string.cursor_select_and_double_tap),
                )
        }

        ControlScheme.NUMPAD_TOGGLE -> {
            mapOf(
                    KeyEvent.KEYCODE_1 to tr(R.string.zoom_out),
                    KeyEvent.KEYCODE_2 to tr(R.string.cursor_up_and_scroll_up),
                    KeyEvent.KEYCODE_3 to tr(R.string.zoom_in),
                    KeyEvent.KEYCODE_4 to tr(R.string.cursor_left_and_scroll_left),
                    KeyEvent.KEYCODE_5 to tr(R.string.cursor_select_and_double_tap),
                    KeyEvent.KEYCODE_6 to tr(R.string.cursor_right_and_scroll_right),
                    KeyEvent.KEYCODE_7 to "",
                    KeyEvent.KEYCODE_8 to tr(R.string.cursor_down_and_scroll_down),
                    KeyEvent.KEYCODE_9 to "",
                    KeyEvent.KEYCODE_STAR to "",
                    KeyEvent.KEYCODE_0 to "",
                    KeyEvent.KEYCODE_POUND to "",
                    KeyEvent.KEYCODE_DPAD_UP to "",
                    KeyEvent.KEYCODE_DPAD_DOWN to "",
                    KeyEvent.KEYCODE_DPAD_LEFT to "",
                    KeyEvent.KEYCODE_DPAD_RIGHT to "",
                    KeyEvent.KEYCODE_DPAD_CENTER to tr(R.string.cursor_select_and_double_tap),
                )
        }

        ControlScheme.TV -> {
            emptyMap()
        }
    }

/** The same for the grid cursor. */
val GRID_RESERVED_KEYS: Map<Int, String> get() =
    mapOf(
            KeyEvent.KEYCODE_1 to tr(R.string.click_cell_1),
            KeyEvent.KEYCODE_2 to tr(R.string.click_cell_2),
            KeyEvent.KEYCODE_3 to tr(R.string.click_cell_3),
            KeyEvent.KEYCODE_4 to tr(R.string.click_cell_4),
            KeyEvent.KEYCODE_5 to tr(R.string.click_cell_5),
            KeyEvent.KEYCODE_6 to tr(R.string.click_cell_6),
            KeyEvent.KEYCODE_7 to tr(R.string.click_cell_7),
            KeyEvent.KEYCODE_8 to tr(R.string.click_cell_8),
            KeyEvent.KEYCODE_9 to tr(R.string.click_cell_9),
            KeyEvent.KEYCODE_STAR to tr(R.string.zoom_out),
            KeyEvent.KEYCODE_0 to tr(R.string.zoom_in),
            KeyEvent.KEYCODE_POUND to "",
            KeyEvent.KEYCODE_DPAD_UP to tr(R.string.scroll_up),
            KeyEvent.KEYCODE_DPAD_DOWN to tr(R.string.scroll_down),
            KeyEvent.KEYCODE_DPAD_LEFT to tr(R.string.scroll_left),
            KeyEvent.KEYCODE_DPAD_RIGHT to tr(R.string.scroll_right),
            KeyEvent.KEYCODE_DPAD_CENTER to tr(R.string.double_tap),
        )

/** Deletes the picture the user had set. */
fun clearImage(imagePath: String?, onCleared: () -> Unit) {
    imagePath?.takeIf { it.isNotEmpty() }?.let { path ->
        File(path).takeIf { it.exists() }?.delete()
        Logger.d("Custom icon deleted")
    }
    onCleared()
}

suspend fun savePickedImage(
    context: Context,
    uri: Uri,
    oldPath: String?,
    onCleared: () -> Unit,
    updatePreference: (String) -> Unit
) {
    // Save the new picture first: if it fails, the old one is still there.
    val savedImagePath = saveImageToAppStorage(context, uri)
    clearImage(oldPath, onCleared)
    updatePreference(savedImagePath)
}

suspend fun saveImageToAppStorage(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val mimeType = context.contentResolver.getType(uri)

    val extension = MimeTypeMap.getSingleton()
        .getExtensionFromMimeType(mimeType)
        ?.lowercase(Locale.getDefault())
        ?.takeIf {
            it in listOf("jpg", "jpeg", "png", "gif", "bmp", "webp")
        } ?: run {
        val uriPath = uri.path
        uriPath?.substringAfterLast('.')?.lowercase(Locale.getDefault())?.takeIf {
            it in listOf("jpg", "jpeg", "png", "gif", "bmp", "webp")
        } ?: "png"
    }

    val fileName = "cursor_${UUID.randomUUID()}.$extension"
    val file = File(context.filesDir, fileName)
    val maxBytes = 5L * 1024 * 1024   // custom cursor icons do not need to be huge

    try {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Could not open the picked image")
        input.use { source ->
            FileOutputStream(file).use { output ->
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val n = source.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("Image is larger than 5 MB")
                    output.write(buf, 0, n)
                }
            }
        }
    } catch (e: IOException) {
        file.delete()
        Logger.e("Failed to save image from uri $uri to file ${file.name}", e)
        throw e
    }

    return@withContext file.absolutePath
}
