package fr.muscu.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

class MuscuRepository(
    private val context: Context,
    private val db: AppDatabase,
) {
    data class BackupExport(
        val json: String,
        val exerciseCount: Int,
        val entryCount: Int,
        val measurementCount: Int,
        val missingImages: List<String>,
    )

    private val exerciseDao = db.exerciseDao()
    private val entryDao = db.entryDao()
    private val measurementDao = db.measurementDao()

    val exercises = exerciseDao.observeAll()
    val entries = entryDao.observeAll()
    val measurements = measurementDao.observeAll()

    /** Complete portable backup for the Android-to-web migration, including custom images. */
    suspend fun exportBackup(): BackupExport = withContext(Dispatchers.IO) {
        val missingImages = mutableListOf<String>()
        fun imageData(path: String?, exerciseName: String, phase: String): String? {
            if (path == null) return null
            return try {
                val bytes = if (path.startsWith(EXERCISE_ASSET_PREFIX)) {
                    context.assets.open(path.removePrefix(EXERCISE_ASSET_PREFIX)).use { it.readBytes() }
                } else {
                    File(path).takeIf { it.isFile }?.readBytes()
                        ?: throw IOException("Image introuvable : $path")
                }
                val mime = if (path.endsWith(".png", true)) "image/png" else "image/jpeg"
                "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            } catch (_: Exception) {
                missingImages += "$exerciseName ($phase)"
                null
            }
        }
        val exerciseRows = exerciseDao.getAllForExport()
        val entryRows = entryDao.getAllForExport()
        val measurementRows = measurementDao.getAllForExport()
        val exercisesJson = JSONArray().apply {
            exerciseRows.forEach { x -> put(JSONObject().apply {
                put("id", x.id); put("name", x.name); put("colorIndex", x.colorIndex)
                put("createdAt", x.createdAt); put("imagePath", x.imagePath ?: JSONObject.NULL)
                put("endImagePath", x.endImagePath ?: JSONObject.NULL)
                put("image", imageData(x.imagePath, x.name, "départ") ?: JSONObject.NULL)
                put("endImage", imageData(x.endImagePath, x.name, "fin") ?: JSONObject.NULL)
            }) }
        }
        val entriesJson = JSONArray().apply {
            entryRows.forEach { x -> put(JSONObject().apply {
                put("id", x.id); put("exerciseId", x.exerciseId); put("epochDay", x.epochDay)
                put("sets", x.sets); put("reps", x.reps); put("weightKg", x.weightKg); put("createdAt", x.createdAt)
            }) }
        }
        val measurementsJson = JSONArray().apply {
            measurementRows.forEach { x -> put(JSONObject().apply {
                put("id", x.id); put("epochDay", x.epochDay)
                put("bicepsLeftCm", x.bicepsLeftCm ?: JSONObject.NULL)
                put("bicepsRightCm", x.bicepsRightCm ?: JSONObject.NULL)
                put("shouldersCm", x.shouldersCm ?: JSONObject.NULL); put("createdAt", x.createdAt)
            }) }
        }
        val json = JSONObject().apply {
            put("format", "muscu-android-backup-v1"); put("exportedAt", System.currentTimeMillis())
            put("exercises", exercisesJson); put("entries", entriesJson); put("measurements", measurementsJson)
        }.toString()
        BackupExport(json, exerciseRows.size, entryRows.size, measurementRows.size, missingImages)
    }

    suspend fun getExercise(id: Long) = exerciseDao.getById(id)

    suspend fun nameExists(name: String, excludeId: Long) =
        exerciseDao.countWithName(name, excludeId) > 0

    suspend fun saveExercise(exercise: Exercise): Long =
        if (exercise.id == 0L) exerciseDao.insert(exercise)
        else exerciseDao.update(exercise).let { exercise.id }

    suspend fun deleteExercise(exercise: Exercise) {
        db.withTransaction {
            entryDao.deleteForExercise(exercise.id)
            exerciseDao.delete(exercise.id)
        }
        deleteImage(exercise.imagePath)
        deleteImage(exercise.endImagePath)
    }

    /** Dernière valeur saisie pour cet exercice (pour pré-remplir la saisie). */
    suspend fun latestEntryFor(exerciseId: Long, excludeEntryId: Long = -1) =
        entryDao.latestFor(exerciseId, excludeEntryId)

    suspend fun saveEntry(
        id: Long,
        exerciseId: Long,
        date: LocalDate,
        sets: Int,
        reps: Int,
        weightKg: Double,
    ) {
        val entry = WorkoutEntry(
            id = id,
            exerciseId = exerciseId,
            epochDay = date.toEpochDay(),
            sets = sets,
            reps = reps,
            weightKg = weightKg,
        )
        if (id == 0L) entryDao.insert(entry) else entryDao.update(entry)
    }

    suspend fun deleteEntry(id: Long) = entryDao.delete(id)

    // --- Mensurations ---

    suspend fun saveMeasurement(
        id: Long,
        date: LocalDate,
        bicepsLeftCm: Double?,
        bicepsRightCm: Double?,
        shouldersCm: Double?,
    ) {
        val measurement = Measurement(
            id = id,
            epochDay = date.toEpochDay(),
            bicepsLeftCm = bicepsLeftCm,
            bicepsRightCm = bicepsRightCm,
            shouldersCm = shouldersCm,
        )
        if (id == 0L) measurementDao.insert(measurement) else measurementDao.update(measurement)
    }

    suspend fun deleteMeasurement(id: Long) = measurementDao.delete(id)

    // --- Images d'exercice (stockées dans le stockage interne de l'app) ---

    private val imagesDir: File
        get() = File(context.filesDir, "exercise_images").apply {
            if (!isDirectory && !mkdirs()) throw IOException("Unable to create image directory")
        }

    fun newImageFile(): File = File(imagesDir, "${UUID.randomUUID()}.jpg")

    fun uriForFile(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    suspend fun importImage(uri: Uri): String? {
        var target: File? = null
        return try {
            withContext(Dispatchers.IO) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val longest = maxOf(info.size.width, info.size.height)
                    if (longest > 1600) {
                        decoder.setTargetSize(
                            maxOf(1, (info.size.width * 1600L / longest).toInt()),
                            maxOf(1, (info.size.height * 1600L / longest).toInt()),
                        )
                    }
                }
                try {
                    val transparent = bitmap.hasAlpha()
                    val output = File(imagesDir, "${UUID.randomUUID()}.${if (transparent) "png" else "jpg"}")
                    target = output
                    output.outputStream().use { stream ->
                        val format = if (transparent) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                        if (!bitmap.compress(format, 90, stream)) throw IOException("Image encoding failed")
                    }
                    output.absolutePath
                } finally {
                    bitmap.recycle()
                }
            }
        } catch (e: CancellationException) {
            deleteImage(target?.absolutePath)
            throw e
        } catch (e: IOException) {
            Log.e("MuscuImages", "Unable to import image", e)
            deleteImage(target?.absolutePath)
            null
        } catch (e: SecurityException) {
            Log.e("MuscuImages", "Image access denied", e)
            deleteImage(target?.absolutePath)
            null
        } catch (e: IllegalArgumentException) {
            Log.e("MuscuImages", "Unsupported image", e)
            deleteImage(target?.absolutePath)
            null
        }
    }

    fun deleteImage(path: String?) {
        if (path == null || path.startsWith(EXERCISE_ASSET_PREFIX)) return
        try {
            val file = File(path)
            if (file.exists() && !file.delete()) Log.w("MuscuImages", "Unable to delete image")
        } catch (e: SecurityException) {
            Log.e("MuscuImages", "Image deletion denied", e)
        }
    }
}
