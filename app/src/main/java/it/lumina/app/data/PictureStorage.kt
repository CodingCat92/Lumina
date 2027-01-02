package it.lumina.app.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import it.lumina.domain.PictureAssets
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_SIDE = 1920
private const val SOURCE_BYTES = 24 * 1024 * 1024

private fun ByteArray.bounds() = BitmapFactory.Options().also {
    it.inJustDecodeBounds = true
    BitmapFactory.decodeByteArray(this, 0, size, it)
}

private fun Bitmap.oriented(data: ByteArray): Bitmap {
    val exif = runCatching { ExifInterface(data.inputStream()) }.getOrNull() ?: return this
    val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
    val correction = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(90f); postScale(1f, -1f) }
            else -> return this@oriented
        }
    }
    return Bitmap.createBitmap(this, 0, 0, width, height, correction, true)
}

/** Re-encode pixels, stripping filenames, EXIF location and other source metadata. */
@Suppress("DEPRECATION")
internal fun preparePicture(source: ByteArray, title: String): PictureRow {
    val info = source.bounds()
    val longest = max(info.outWidth, info.outHeight)
    require(info.outWidth in 1..32768 && info.outHeight in 1..32768 &&
        info.outMimeType in setOf("image/png","image/jpeg","image/webp","image/heic","image/heif")) {
        "Formato non leggibile. Usa PNG, JPG, WebP o HEIC se supportato dal dispositivo."
    }
    val options = BitmapFactory.Options().apply { inSampleSize=1 }
    while (longest > MAX_SIDE * options.inSampleSize) options.inSampleSize *= 2
    var bitmap = requireNotNull(BitmapFactory.decodeByteArray(source, 0, source.size, options)) { "Immagine non leggibile." }
    try {
        val upright = bitmap.oriented(source)
        if (bitmap !== upright) { bitmap.recycle(); bitmap = upright }
        while (true) {
            val out = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.WEBP, 90, out)) { "Impossibile ottimizzare l’immagine." }
            if (out.size() in 1..PictureAssets.MAX_BYTES) {
                val data = out.toByteArray()
                return PictureRow(PictureAssets.id(data), title.trim().take(120).ifBlank { "Immagine" },
                    Base64.getEncoder().encodeToString(data))
            }
            val scale = .8f
            val reduced = Bitmap.createScaledBitmap(bitmap, (bitmap.width*scale).roundToInt().coerceAtLeast(1),
                (bitmap.height*scale).roundToInt().coerceAtLeast(1), true)
            check(reduced !== bitmap) { "Immagine troppo pesante." }
            bitmap.recycle()
            bitmap = reduced
        }
    } finally { bitmap.recycle() }
}

internal fun readPicture(resolver: ContentResolver, uri: Uri): PictureRow {
    val title = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null
        }
    }.getOrNull() ?: "Immagine"
    val bytes = requireNotNull(resolver.openInputStream(uri)) { "Immagine non leggibile." }.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while(true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(out.size()+n <= SOURCE_BYTES) { "L’immagine supera 24 MiB. Riduci il file e riprova." }
            out.write(buffer,0,n)
        }
        out.toByteArray()
    }
    return preparePicture(bytes, title)
}

internal fun PictureRow.bytes(): ByteArray = Base64.getDecoder().decode(encoded)

internal fun PictureRow.checked(): PictureRow {
    val data = bytes()
    require(title.isNotBlank() && title.length<=120 && data.size in 1..PictureAssets.MAX_BYTES &&
        id == PictureAssets.id(data)) { "L’archivio contiene un’immagine non valida." }
    val bounds = data.bounds()
    require(bounds.outMimeType=="image/webp" && bounds.outWidth in 1..MAX_SIDE && bounds.outHeight in 1..MAX_SIDE) {
        "Formato o dimensioni dell’immagine non validi."
    }
    requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size)) { "Immagine danneggiata." }.recycle()
    return this
}

internal fun PictureRow.bitmap(large: Boolean): Bitmap? {
    val data = bytes()
    val options = data.bounds()
    options.inJustDecodeBounds = false
    val target = if (large) MAX_SIDE else 640
    options.inSampleSize = 1
    while (max(options.outWidth,options.outHeight) / options.inSampleSize > target) options.inSampleSize *= 2
    return BitmapFactory.decodeByteArray(data,0,data.size,options)
}
