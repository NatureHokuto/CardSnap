package jp.meishireader.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log

data class OcrTextLine(
    val text: String,
    val height: Int,
    val source: String,
    val boundingBox: Rect? = null,
    val confidence: Float? = null
)

object PaddleOcrEngine {
    private const val TAG = "PaddleOcrEngine"
    private const val BRIDGE_CLASS = "jp.meishireader.app.paddle.PaddleOcrBridge"

    @Volatile
    private var initialized = false

    @Volatile
    private var bridgeInstance: Any? = null

    fun isAvailable(context: Context): Boolean {
        ensureInitialized(context)
        return bridgeInstance != null
    }

    fun recognizeLines(context: Context, bitmap: Bitmap?): List<OcrTextLine> {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return emptyList()
        ensureInitialized(context)
        val bridge = bridgeInstance ?: return emptyList()
        return try {
            val method = bridge.javaClass.getMethod("recognize", Bitmap::class.java)
            val rawResult = method.invoke(bridge, bitmap) as? List<*> ?: return emptyList()
            rawResult.mapNotNull { item ->
                when (item) {
                    is OcrTextLine -> item.takeIf { it.text.isNotBlank() }
                    is String -> item.trim().takeIf { it.isNotBlank() }?.let {
                        OcrTextLine(text = it, height = 0, source = "PaddleOCR")
                    }
                    else -> null
                }
            }
        } catch (_: Exception) {
            Log.w(TAG, "PaddleOCR recognition failed")
            emptyList()
        }
    }

    private fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            try {
                val clazz = Class.forName(BRIDGE_CLASS)
                val instance = try {
                    clazz.getField("INSTANCE").get(null)
                } catch (_: NoSuchFieldException) {
                    clazz.getDeclaredConstructor().newInstance()
                }
                try {
                    val initMethod = instance.javaClass.getMethod("init", Context::class.java)
                    val ok = initMethod.invoke(instance, context.applicationContext) as? Boolean ?: true
                    if (ok) bridgeInstance = instance
                } catch (_: NoSuchMethodException) {
                    bridgeInstance = instance
                }
            } catch (_: ClassNotFoundException) {
                bridgeInstance = null
            } catch (_: Exception) {
                Log.w(TAG, "Failed to initialize PaddleOCR bridge")
                bridgeInstance = null
            } finally {
                initialized = true
            }
        }
    }
}
