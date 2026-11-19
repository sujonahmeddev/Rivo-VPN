package app.rivo.vpn.ui.screens.qr

import android.graphics.Bitmap
import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Compact payload embedded in RIVO-generated QR codes.
 * Format: "rivo://config/v1/" + Base64URL(JSON[QrConfigPayload]) — no encryption, so the
 * user chooses explicitly whether the password is included. Receivers treat it like any
 * other share payload and save it locally; credentials are never sent anywhere.
 */
object RivoQrCodec {

    const val PREFIX = "rivo://config/v1/"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    data class QrConfigPayload(
        val n: String,
        val p: String,
        val h: String,
        val o: Int,
        val u: String = "",
        val w: String = "",
        val e: Map<String, String> = emptyMap()
    )

    fun encode(config: VpnConfig, includeSecret: Boolean): String {
        val payload = QrConfigPayload(
            n = config.name,
            p = config.protocol.name,
            h = config.host,
            o = config.port,
            u = config.username,
            w = if (includeSecret) config.password else "",
            e = config.extras
        )
        val bytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        return PREFIX + android.util.Base64.encodeToString(bytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    }

    fun looksLikeRivoQr(text: String): Boolean = text.startsWith(PREFIX)

    fun decode(text: String): VpnConfig? {
        if (!looksLikeRivoQr(text)) return null
        return runCatching {
            val raw = android.util.Base64.decode(text.removePrefix(PREFIX), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
            val payload = json.decodeFromString<QrConfigPayload>(String(raw, Charsets.UTF_8))
            val protocol = Protocol.fromName(payload.p) ?: return null
            VpnConfig(
                id = UUID.randomUUID().toString(),
                name = payload.n.ifBlank { "QR import" },
                protocol = protocol,
                host = payload.h,
                port = payload.o.coerceIn(1, 65535),
                username = payload.u,
                password = payload.w,
                extras = payload.e
            )
        }.getOrNull()
    }

    /** Renders a QR code for [content], or null when the content exceeds QR capacity. */
    fun renderQr(content: String, sizePx: Int = 900): Bitmap? = runCatching {
        val hints = mapOf(
            com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M,
            com.google.zxing.EncodeHintType.MARGIN to 2,
            com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(content, com.google.zxing.BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (y in 0 until sizePx) {
            for (x in 0 until sizePx) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) 0xFF211A31.toInt() else 0xFFFFFFFF.toInt())
            }
        }
        bitmap
    }.getOrNull()

    /** Decodes the first QR/barcode found in [bitmap], or null. */
    fun decodeBitmap(bitmap: Bitmap): String? = runCatching {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = com.google.zxing.RGBLuminanceSource(width, height, pixels)
        val binary = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))
        com.google.zxing.MultiFormatReader().decode(binary)?.text
    }.getOrNull()
}
