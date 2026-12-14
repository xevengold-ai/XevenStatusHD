package com.xeven.statushd

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import java.text.DecimalFormat
import java.util.concurrent.Executors

@androidx.annotation.OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var videoButton: Button
    private lateinit var photoButton: Button
    private lateinit var compressVideoButton: Button
    private lateinit var compressPhotoButton: Button
    private lateinit var historyButton: Button
    private var selectedVideo: Uri? = null
    private var selectedPhoto: Uri? = null
    private var transformer: Transformer? = null
    private var outputFile: File? = null
    private val worker = Executors.newSingleThreadExecutor()

    private val pickVideo = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedVideo = uri
        compressVideoButton.isEnabled = uri != null
        if (uri != null) status.text = "Video dipilih ✓\nTekan Kompres Video untuk melanjutkan."
    }
    private val pickPhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedPhoto = uri
        compressPhotoButton.isEnabled = uri != null
        if (uri != null) status.text = "Foto dipilih ✓\nTekan Kompres Foto untuk melanjutkan."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(16, 16, 39)
        window.navigationBarColor = android.graphics.Color.rgb(16, 16, 39)
        buildScreen()
    }

    private fun buildScreen() {
        val bg = 0xFF0C0C1F.toInt()
        val white = android.graphics.Color.WHITE
        val purple = 0xFF8B5CF6.toInt()
        val blue = 0xFF3B82F6.toInt()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 24)
            setBackgroundColor(bg)
        }
        val brand = TextView(this).apply {
            text = "XEVEN"
            textSize = 34f
            letterSpacing = .12f
            setTextColor(white)
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
        }
        val sub = TextView(this).apply {
            text = "STATUS HD  •  PHOTO & VIDEO COMPRESSOR"
            textSize = 10f
            letterSpacing = .12f
            setTextColor(0xFFB9A7FF.toInt())
            gravity = Gravity.CENTER
        }
        val line = View(this).apply { setBackgroundColor(purple) }
        val intro = TextView(this).apply {
            text = "Foto dan video lebih ringan,\nsiap dibagikan ke WhatsApp."
            textSize = 21f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 20)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        videoButton = makeButton("PILIH VIDEO", blue) { pickVideo.launch("video/*") }
        photoButton = makeButton("PILIH FOTO", blue) { pickPhoto.launch("image/*") }
        compressVideoButton = makeButton("OPTIMALKAN VIDEO • HINGGA 1080p", purple) { compressVideo() }.apply { isEnabled = false }
        compressPhotoButton = makeButton("OPTIMALKAN FOTO • HD", purple) { compressPhoto() }.apply { isEnabled = false }
        historyButton = makeButton("LIHAT HASIL TERSIMPAN", 0xFF343454.toInt()) { showHistory() }
        status = TextView(this).apply {
            text = "Belum ada file dipilih.\n\nPilih foto atau video dari galeri."
            textSize = 14f
            setTextColor(0xFFD6D3E8.toInt())
            gravity = Gravity.CENTER
            setPadding(12, 20, 12, 20)
        }
        val note = TextView(this).apply {
            text = "Pemrosesan dilakukan di perangkat. Video ditargetkan maksimal 1080p tanpa memperbesar sumber beresolusi rendah. Foto disimpan JPEG kualitas 94 dengan sisi maksimal 3072 px. WhatsApp dapat mengompres ulang saat status diunggah."
            textSize = 11f
            setTextColor(0xFF9CA3AF.toInt())
            gravity = Gravity.CENTER
            setPadding(8, 12, 8, 8)
        }
        page.addView(brand)
        page.addView(sub)
        page.addView(line, LinearLayout.LayoutParams(-1, 3).apply { setMargins(42, 16, 42, 0) })
        page.addView(intro)
        listOf(videoButton, compressVideoButton, photoButton, compressPhotoButton, historyButton).forEach {
            page.addView(it, LinearLayout.LayoutParams(-1, 52).apply { setMargins(0, 5, 0, 5) })
        }
        page.addView(status, LinearLayout.LayoutParams(-1, -2))
        page.addView(note)
        val scroll = ScrollView(this).apply { addView(page) }
        setContentView(scroll)
    }

    private fun makeButton(label: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(android.graphics.Color.WHITE)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(color))
        setOnClickListener { action() }
    }

    private fun outputFolder(): File {
        val folder = File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "XevenStatusHD")
        if (!folder.exists()) folder.mkdirs()
        return folder
    }

    private fun compressVideo() {
        val uri = selectedVideo ?: return
        try {
            outputFile = File(outputFolder(), "Xeven_Video_${System.currentTimeMillis()}.mp4")
            setBusy(true, "Sedang memproses video…\nWaktu proses bergantung pada durasi dan kemampuan HP.")
            // Keep the source height when it is below 1080p; never upscale a small video.
            val retriever = MediaMetadataRetriever()
            val targetHeight = try {
                retriever.setDataSource(this, uri)
                val sourceHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1080
                sourceHeight.coerceAtMost(1080).coerceAtLeast(240)
            } finally {
                retriever.release()
            }
            val edited = EditedMediaItem.Builder(MediaItem.fromUri(uri))
                .setEffects(Effects(emptyList(), listOf(Presentation.createForHeight(targetHeight))))
                .build()
            // Request high-quality H.264 for status sharing. Device encoders may clamp this value.
            val encoderFactory = DefaultEncoderFactory.Builder(this)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(8_000_000)
                        .build()
                )
                .build()

            transformer = Transformer.Builder(this)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        setBusy(false, "Video selesai ✓\nUkuran hasil: ${formatSize(outputFile?.length() ?: 0)}")
                        shareResult()
                    }
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: androidx.media3.transformer.ExportException) {
                        outputFile?.delete()
                        setBusy(false, "Kompresi video gagal. ${exportException.message ?: "Format mungkin tidak didukung."}")
                    }
                }).build()
            transformer?.start(edited, outputFile!!.absolutePath)
        } catch (e: Exception) {
            setBusy(false, "Tidak dapat memulai kompresi: ${e.localizedMessage}")
        }
    }

    private fun compressPhoto() {
        val uri = selectedPhoto ?: return
        setBusy(true, "Sedang mengompres foto…")
        worker.execute {
            try {
                val resolver = contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    ?: throw IllegalStateException("Foto tidak dapat dibuka")
                var sample = 1
                while (bounds.outWidth / sample > 3072 || bounds.outHeight / sample > 3072) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    ?: throw IllegalStateException("Format foto tidak didukung")
                try {
                    // Respect EXIF rotation and mirrored orientations.
                    val exif = resolver.openInputStream(uri)?.use { ExifInterface(it) }
                    val degrees = exif?.rotationDegrees?.toFloat() ?: 0f
                    val flipped = exif?.isFlipped == true
                    if (degrees != 0f || flipped) {
                        val matrix = Matrix().apply {
                            if (degrees != 0f) postRotate(degrees)
                            if (flipped) postScale(-1f, 1f)
                        }
                        val corrected = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                        if (corrected !== bitmap) bitmap.recycle()
                        bitmap = corrected
                    }
                    val file = File(outputFolder(), "Xeven_Foto_${System.currentTimeMillis()}.jpg")
                    file.outputStream().use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)) throw IllegalStateException("Gagal menyimpan JPEG")
                    }
                    outputFile = file
                    runOnUiThread {
                        setBusy(false, "Foto selesai ✓\nUkuran hasil: ${formatSize(file.length())}")
                        shareResult()
                    }
                } finally { bitmap.recycle() }
            } catch (e: Exception) {
                runOnUiThread { setBusy(false, "Kompresi foto gagal: ${e.localizedMessage}") }
            }
        }
    }

    private fun setBusy(busy: Boolean, message: String) {
        status.text = message
        videoButton.isEnabled = !busy
        photoButton.isEnabled = !busy
        compressVideoButton.isEnabled = !busy && selectedVideo != null
        compressPhotoButton.isEnabled = !busy && selectedPhoto != null
        historyButton.isEnabled = !busy
    }

    private fun shareResult() {
        val file = outputFile ?: return
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
        val mime = if (file.extension.equals("mp4", true)) "video/mp4" else "image/jpeg"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // Open WhatsApp directly when installed; otherwise use the system share sheet.
        try {
            intent.setPackage("com.whatsapp")
            startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            intent.setPackage(null)
            startActivity(Intent.createChooser(intent, "Bagikan hasil melalui"))
        }
    }

    private fun showHistory() {
        val files = outputFolder().listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()
        if (files.isEmpty()) {
            status.text = "Belum ada hasil. Pilih foto atau video lalu kompres terlebih dahulu."
            return
        }
        val labels = files.take(30).map { "${it.name}\n${formatSize(it.length())}" }
        AlertDialogBuilder.show(this, labels) { index ->
            outputFile = files[index]
            status.text = "Dipilih: ${files[index].name}\nUkuran: ${formatSize(files[index].length())}"
            shareResult()
        }
    }

    private fun formatSize(bytes: Long): String = "${DecimalFormat("0.00").format(bytes / (1024.0 * 1024.0))} MB"

    override fun onDestroy() {
        transformer?.cancel()
        worker.shutdown()
        super.onDestroy()
    }
}

private object AlertDialogBuilder {
    fun show(activity: android.app.Activity, items: List<String>, onPick: (Int) -> Unit) {
        android.app.AlertDialog.Builder(activity)
            .setTitle("Hasil XEVEN STATUS HD")
            .setItems(items.toTypedArray()) { _, which -> onPick(which) }
            .setNegativeButton("Tutup", null)
            .show()
    }
}
