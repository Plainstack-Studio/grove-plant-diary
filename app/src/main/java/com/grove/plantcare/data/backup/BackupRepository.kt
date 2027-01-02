package com.grove.plantcare.data.backup

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.grove.plantcare.data.local.GroveDatabase
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.data.local.PlantPhotoEntity
import com.grove.plantcare.data.media.ImageStore
import com.grove.plantcare.data.prefs.SettingsStore
import com.grove.plantcare.domain.model.UnknownPlant
import com.grove.plantcare.domain.profile.PlantPlacement
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupRepository(
    private val context: Context,
    private val database: GroveDatabase,
    private val settingsStore: SettingsStore,
    private val imageStore: ImageStore,
) {
    private val gson = Gson()
    private val dao = database.plantDao()

    suspend fun exportTo(uri: Uri) {
        val plants = dao.getAllPlants()
        val watering = dao.getAllWatering()
        val photos = dao.getAllPhotos()
        val settings = settingsStore.settings.first()
        val photoEntries = photos.map { photo ->
            val fileName = "plant_${photo.plantId}_${photo.id}_${File(photo.filePath).name}"
            photo to fileName
        }
        val backup = GroveBackup(
            settings = BackupSettings.from(settings),
            plantNetApiKey = settingsStore.getPlantNetApiKey(),
            plants = plants,
            watering = watering,
            photos = photoEntries.map { (photo, fileName) -> photo.toBackupPhoto(fileName) },
        )
        context.contentResolver.openOutputStream(uri)?.use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(gson.toJson(backup).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                photoEntries.forEach { (photo, fileName) ->
                    val file = File(photo.filePath)
                    if (file.exists()) {
                        zip.putNextEntry(ZipEntry("photos/$fileName"))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                plants.mapNotNull { it.coverPhotoPath }.distinct().forEach { path ->
                    val already = photoEntries.any { it.first.filePath == path }
                    val file = File(path)
                    if (!already && file.exists()) {
                        zip.putNextEntry(ZipEntry("photos/cover_${file.name}"))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        } ?: error("Unable to write backup file")
    }

    suspend fun importFrom(uri: Uri) {
        val tempDir = File(context.cacheDir, "backup_import").apply {
            deleteRecursively()
            mkdirs()
        }
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val outFile = File(tempDir, entry.name)
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { zip.copyTo(it) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: error("Unable to read backup file")

        val manifestFile = File(tempDir, "manifest.json")
        require(manifestFile.exists()) { "This file is not a Grove backup." }
        val backup = gson.fromJson(manifestFile.readText(), GroveBackup::class.java)
        require(backup.formatVersion == 1) { "Unsupported backup format." }

        dao.deleteAllWatering()
        dao.deleteAllPhotos()
        dao.deleteAllPlants()
        imageStore.clearAllPhotos()

        val photosDir = imageStore.photosDirectory()
        val restoredPaths = mutableMapOf<String, String>()
        backup.photos.forEach { photo ->
            val source = File(tempDir, "photos/${photo.fileName}")
            if (source.exists()) {
                val dest = File(photosDir, photo.fileName)
                source.copyTo(dest, overwrite = true)
                restoredPaths[photo.fileName] = dest.absolutePath
                photo.originalPath?.let { restoredPaths[it] = dest.absolutePath }
            }
        }
        File(tempDir, "photos").listFiles()?.forEach { file ->
            if (file.name.startsWith("cover_")) {
                val dest = File(photosDir, file.name)
                file.copyTo(dest, overwrite = true)
                restoredPaths[file.name] = dest.absolutePath
            }
        }

        backup.plants.forEach { plant ->
            val cover = plant.coverPhotoPath?.let { original ->
                restoredPaths[original]
                    ?: restoredPaths.entries.firstOrNull { original.endsWith(File(it.key).name) }?.value
                    ?: backup.photos.firstOrNull { it.plantId == plant.id }?.let { restoredPaths[it.fileName] }
            }
            dao.insertPlantReplace(sanitizeImportedPlant(plant.copy(coverPhotoPath = cover)))
        }
        backup.watering.forEach { dao.insertWateringReplace(it) }
        backup.photos.forEach { photo ->
            val path = restoredPaths[photo.fileName] ?: return@forEach
            dao.insertPhoto(
                PlantPhotoEntity(
                    id = photo.id,
                    plantId = photo.plantId,
                    filePath = path,
                    takenAtMillis = photo.takenAtMillis,
                ),
            )
        }
        val currentSettings = settingsStore.settings.first()
        settingsStore.restoreSettings(
            backup.settings.toAppSettings(
                current = currentSettings,
                notificationsAllowed = com.grove.plantcare.work.WateringReminderController.notificationsAllowed(context),
            ),
        )
        com.grove.plantcare.work.WateringReminderController.refresh(context)
        settingsStore.setPlantNetApiKey(backup.plantNetApiKey)
        tempDir.deleteRecursively()
    }

    companion object {
        fun sanitizeImportedPlant(plant: PlantEntity): PlantEntity {
            val scientific = plant.scientificName.orEmpty()
            val common = plant.commonName.orEmpty()
            val unknown = UnknownPlant.isUnknown(scientific, common)
            val interval = plant.wateringIntervalDays.takeIf { it > 0 } ?: 3
            return PlantEntity(
                id = plant.id,
                nickname = plant.nickname,
                scientificName = if (unknown) UnknownPlant.SCIENTIFIC_NAME else scientific,
                commonName = if (unknown) UnknownPlant.COMMON_NAME else common.ifBlank { scientific },
                coverPhotoPath = plant.coverPhotoPath,
                sunlight = plant.sunlight.orEmpty().ifBlank { "Bright, partial sun" },
                wateringIntervalDays = interval,
                fertilizerSchedule = plant.fertilizerSchedule.orEmpty().ifBlank {
                    "Feed monthly during the growing season with a balanced fertilizer."
                },
                minSafeTempF = plant.minSafeTempF,
                minHardyZone = plant.minHardyZone.orEmpty(),
                careNotes = plant.careNotes.orEmpty(),
                lastWateredEpochDay = plant.lastWateredEpochDay,
                nextWateringEpochDay = plant.nextWateringEpochDay,
                addedEpochDay = plant.addedEpochDay,
                repotReminderEnabled = plant.repotReminderEnabled,
                repotIntervalMonths = plant.repotIntervalMonths.takeIf { it > 0 } ?: 15,
                lastRepottedEpochDay = plant.lastRepottedEpochDay,
                status = plant.status.orEmpty().ifBlank { "ACTIVE" },
                statusEpochDay = plant.statusEpochDay,
                statusNote = plant.statusNote,
                notes = plant.notes.orEmpty(),
                createdAtMillis = plant.createdAtMillis,
                updatedAtMillis = plant.updatedAtMillis,
                placement = PlantPlacement.fromStorage(plant.placement).name,
            )
        }
    }
}
