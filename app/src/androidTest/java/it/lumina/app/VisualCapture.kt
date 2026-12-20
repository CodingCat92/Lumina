package it.lumina.app

import android.content.ContentValues
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.test.platform.app.InstrumentationRegistry

/** Public test-only media survives UTP uninstall, so CI can collect actual rendered screenshots. */
fun ComposeTestRule.captureVisual(name:String) {
    waitForIdle()
    val bitmap=onRoot().captureToImage().asAndroidBitmap()
    writeVisual(name,bitmap)
}
fun writeVisual(name:String,bitmap:Bitmap) {
    val resolver=InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    val values=ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME,"$name.png")
        put(MediaStore.Images.Media.MIME_TYPE,"image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/LuminaTests")
        put(MediaStore.Images.Media.IS_PENDING,1)
    }
    val uri=checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values))
    resolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    values.clear(); values.put(MediaStore.Images.Media.IS_PENDING,0); resolver.update(uri,values,null,null)
}
