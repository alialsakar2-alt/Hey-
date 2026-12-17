package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ZynkMessage
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

object MediaHelper {
    fun uriToCompressedBase64(context: Context, uri: Uri, dataSaver: Boolean): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val bytes = input.use { it.readBytes() }
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val maxDim = if (dataSaver) 420 else 760
            val scale = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else original

            val out = ByteArrayOutputStream()
            var quality = if (dataSaver) 55 else 78
            do {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                quality -= 10
            } while (out.size() > 170_000 && quality >= 30)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bitmap(b64: String): Bitmap? {
        if (b64.isBlank()) return null
        return try {
            val raw = Base64.decode(b64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(raw, 0, raw.size)
        } catch (_: Exception) {
            null
        }
    }

    fun readSmallFileAsBase64(context: Context, uri: Uri): Pair<String, String>? {
        return try {
            var name = "Document"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(idx) ?: name
                }
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val capped = if (bytes.size > 160_000) bytes.copyOf(160_000) else bytes
            name to Base64.encodeToString(capped, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(): Boolean {
        return try {
            val file = File(context.cacheDir, "zynk_voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(32_000)
            rec.setAudioSamplingRate(16_000)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            true
        } catch (_: Exception) {
            stopAndDiscard()
            false
        }
    }

    fun stopAndEncodeBase64(): String? {
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            val file = outputFile ?: return null
            val bytes = file.readBytes()
            file.delete()
            if (bytes.isEmpty() || bytes.size > 180_000) null
            else Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            stopAndDiscard()
            null
        }
    }

    fun stopAndDiscard() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}

object VoiceNotePlayer {
    private var player: MediaPlayer? = null

    fun playBase64(context: Context, base64Audio: String, onComplete: () -> Unit) {
        stop()
        try {
            val bytes = Base64.decode(base64Audio, Base64.NO_WRAP)
            val tmp = File(context.cacheDir, "zynk_play_${System.currentTimeMillis()}.m4a")
            tmp.writeBytes(bytes)
            val mp = MediaPlayer()
            mp.setDataSource(tmp.absolutePath)
            mp.setOnCompletionListener {
                tmp.delete()
                stop()
                onComplete()
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (_: Exception) {
            onComplete()
        }
    }

    fun stop() {
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }
}

object ZynkNotificationHelper {
    private const val CHANNEL_ID = "zynk_messages_calls"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Zynk Messages & Calls",
                    NotificationManager.IMPORTANCE_HIGH
                )
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun showIncomingAlert(context: Context, title: String, body: String, id: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

object ZynkBackupHelper {
    fun exportMessagesJson(zynkId: String, messages: List<ZynkMessage>): String {
        val root = JSONObject()
        root.put("app", "Zynk")
        root.put("zynkId", zynkId)
        root.put("exportedAt", System.currentTimeMillis())
        val arr = JSONArray()
        messages.forEach { m ->
            val obj = JSONObject()
            obj.put("chatId", m.chatId)
            obj.put("senderName", m.senderName)
            obj.put("type", m.type)
            obj.put("body", m.body)
            obj.put("timestamp", m.createdAt?.toDate()?.time ?: 0L)
            arr.put(obj)
        }
        root.put("messages", arr)
        return root.toString(2)
    }

    fun countImportedMessages(jsonText: String): Int {
        return try {
            val root = JSONObject(jsonText)
            root.optJSONArray("messages")?.length() ?: 0
        } catch (_: Exception) {
            -1
        }
    }
}
