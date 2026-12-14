package com.xeven.statushd

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.ImageDecoder
import android.os.Build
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
    private val completedVideoParts = mutableListOf<File>()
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
            text = "Pemrosesan dilakukan di perangkat. Video dibagi otomatis menjadi bagian maksimal 30 detik dan ditargetkan maksimal 1080p tanpa memperbesar sumber beresolusi rendah. Foto disimpan JPEG kualitas 96 dengan sisi maksimal 3072 px. WhatsApp dapat mengompres ulang saat status diunggah."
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
            setBusy(true, "Menganalisis video…")
            completedVideoParts.clear()
            val retriever = MediaMetadataRetriever()
            val durationMs: Long
            val targetHeight: Int
            try {
                retriever.setDataSource(this, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: throw IllegalStateException("Durasi video tidak terbaca")
                val sourceHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1080
                targetHeight = sourceHeight.coerceAtMost(1080).coerceAtLeast(240)
            } finally {
                retriever.release()
            }
            if (durationMs <= 0L) throw IllegalStateException("Durasi video tidak valid")
            val partDurationMs = 30_000L
            val totalParts = ((durationMs + partDurationMs - 1) / partDurationMs).toInt()
            status.text = "Video berdurasi " + (durationMs / 1000) + " detik. Akan dibagi menjadi " + totalParts + " bagian (maksimal 30 detik per bagian)…"
            exportVideoPart(uri, 0L, minOf(partDurationMs, durationMs), 1, totalParts, durationMs, targetHeight)
        } catch (e: Exception) {
            setBusy(false, "Tidak dapat memulai pemrosesan video: " + e.localizedMessage)
        }
    }

    private fun exportVideoPart(
        uri: Uri,
        startMs: Long,
        endMs: Long,
        partNumber: Int,
        totalParts: Int,
        durationMs: Long,
        targetHeight: Int
    ) {
        try {
            status.text = "Memproses bagian " + partNumber + " dari " + totalParts + "…"
            val file = File(outputFolder(), "Xeven_Video_" + System.currentTimeMillis() + "_Part" + partNumber + ".mp4")
            val clipping = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(startMs)
                .setEndPositionMs(endMs)
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(uri)
                .setClippingConfiguration(clipping)
                .build()
            val edited = EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(emptyList(), listOf(Presentation.createForHeight(targetHeight))))
                .build()
            val encoderFactory = DefaultEncoderFactory.Builder(this)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(12_000_000).build()
                )
                .build()

            transformer = Transformer.Builder(this)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        completedVideoParts.add(file)
                        if (partNumber < totalParts) {
                            val nextStart = endMs
                            val nextEnd = minOf(nextStart + 30_000L, durationMs)
                            exportVideoPart(uri, nextStart, nextEnd, partNumber + 1, totalParts, durationMs, targetHeight)
                        } else {
                            setBusy(false, "Video selesai ✓\nBerhasil dibuat menjadi " + completedVideoParts.size + " bagian. Pilih bagian yang ingin dikirim ke Status WhatsApp.")
                            showVideoParts()
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: androidx.media3.transformer.ExportException
                    ) {
                        file.delete()
                        setBusy(false, "Gagal memproses bagian " + partNumber + ". " + (exportException.message ?: "Format mungkin tidak didukung."))
                    }
                }).build()
            transformer?.start(edited, file.absolutePath)
        } catch (e: Exception) {
            setBusy(false, "Gagal memproses bagian " + partNumber + ": " + e.localizedMessage)
        }
    }

    private fun showVideoParts() {
        val parts = completedVideoParts.toList()
        if (parts.isEmpty()) return
        val labels = parts.mapIndexed { index, file ->
            "Bagian " + (index + 1) + " dari " + parts.size + "  •  " + formatSize(file.length())
        }
        AlertDialogBuilder.show(this, labels) { index ->
            outputFile = parts[index]
            status.text = "Dipilih: bagian " + (index + 1) + " dari " + parts.size + "\nMengirim ke WhatsApp…"
            shareResult()
        }
    }

    private fun decodePhoto(uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val scale = minOf(1.0, 3072.0 / maxOf(width, height))
                val targetWidth = (width * scale).toInt().coerceAtLeast(1)
                val targetHeight = (height * scale).toInt().coerceAtLeast(1)
                decoder.setTargetSize(targetWidth, targetHeight)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IllegalStateException("File foto tidak dapat dibaca")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException("Format foto tidak dikenali")
        }
        var sample = 1
        while (bounds.outWidth / sample > 3072 || bounds.outHeight / sample > 3072) sample *= 2
        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("Foto gagal didekode")
        return try {
            val exif = contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
            val degrees = exif?.rotationDegrees?.toFloat() ?: 0f
            val flipped = exif?.isFlipped == true
            if (degrees == 0f && !flipped) bitmap
            else {
                val matrix = Matrix().apply {
                    if (degrees != 0f) postRotate(degrees)
                    if (flipped) postScale(-1f, 1f)
                }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                    if (it !== bitmap) bitmap.recycle()
                }
            }
        } catch (_: Exception) {
            // Some providers do not expose EXIF streams; keep the decoded image instead of failing.
            bitmap
        }
    }

    private fun compressPhoto() {
        val uri = selectedPhoto ?: return
        setBusy(true, "Menyiapkan foto dengan kualitas asli…")
        worker.execute {
            var bitmap: Bitmap? = null
            var tempFile: File? = null
            try {
                val sourceMime = contentResolver.getType(uri)?.lowercase().orEmpty()
                val preserveOriginal = sourceMime == "image/jpeg" || sourceMime == "image/png"
                val folder = outputFolder()
                val extension = when (sourceMime) {
                    "image/png" -> "png"
                    "image/jpeg" -> "jpg"
                    else -> "jpg"
                }
                val finalFile = File(folder, "Xeven_Foto_${System.currentTimeMillis()}.$extension")
                if (preserveOriginal) {
                    contentResolver.openInputStream(uri)?.use { input ->
                        finalFile.outputStream().buffered().use { output -> input.copyTo(output) }
                    } ?: throw IllegalStateException("File foto tidak dapat dibaca")
                    if (!finalFile.exists() || finalFile.length() == 0L) {
                        throw IllegalStateException("File foto asli kosong")
                    }
                    outputFile = finalFile
                    runOnUiThread {
                        setBusy(false, "Foto siap ✓\nFile JPEG/PNG asli dipertahankan tanpa kompresi ulang.\nUkuran: ${formatSize(finalFile.length())}")
                        shareResult()
                    }
                } else {
                    val decodedBitmap = decodePhoto(uri)
                    bitmap = decodedBitmap
                    tempFile = File(folder, "Xeven_Foto_${System.currentTimeMillis()}.jpg.tmp")
                    val convertedFile = File(folder, tempFile.name.removeSuffix(".tmp"))
                    tempFile.outputStream().buffered().use { out ->
                        if (!decodedBitmap.compress(Bitmap.CompressFormat.JPEG, 98, out)) {
                            throw IllegalStateException("Encoder JPEG tidak dapat menyimpan foto")
                        }
                        out.flush()
                    }
                    if (convertedFile.exists()) convertedFile.delete()
                    if (!tempFile.renameTo(convertedFile)) {
                        tempFile.copyTo(convertedFile, overwrite = true)
                        tempFile.delete()
                    }
                    if (!convertedFile.exists() || convertedFile.length() == 0L) {
                        throw IllegalStateException("File hasil foto kosong")
                    }
                    outputFile = convertedFile
                    runOnUiThread {
                        setBusy(false, "Foto berhasil ✓\nResolusi: ${decodedBitmap.width} × ${decodedBitmap.height}\nJPEG kualitas 98.\nUkuran: ${formatSize(convertedFile.length())}")
                        shareResult()
                    }
                }
            } catch (e: Exception) {
                tempFile?.delete()
                runOnUiThread {
                    setBusy(false, "Foto gagal diproses: ${e.javaClass.simpleName}: ${e.localizedMessage ?: "kesalahan tidak diketahui"}")
                }
            } finally {
                bitmap?.recycle()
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
        val mime = when (file.extension.lowercase()) {
            "mp4" -> "video/mp4"
            "png" -> "image/png"
            else -> "image/jpeg"
        }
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
