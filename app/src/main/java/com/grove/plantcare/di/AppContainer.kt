package com.grove.plantcare.di

import android.content.Context
import com.grove.plantcare.data.alerts.ApiAlertCenter
import com.grove.plantcare.data.backup.BackupRepository
import com.grove.plantcare.data.care.CareGuideCatalog
import com.grove.plantcare.data.changelog.ChangelogCatalog
import com.grove.plantcare.data.export.ShowcasePdfExporter
import com.grove.plantcare.data.local.GroveDatabase
import com.grove.plantcare.data.media.ImageStore
import com.grove.plantcare.data.pests.PestGuideCatalog
import com.grove.plantcare.data.pests.PestImageCatalog
import com.grove.plantcare.data.prefs.SettingsStore
import com.grove.plantcare.data.propagation.PropagationCatalog
import com.grove.plantcare.data.repo.IdentificationRepository
import com.grove.plantcare.data.repo.PlantRepository
import com.grove.plantcare.data.repo.WeatherRepository
import com.grove.plantcare.data.update.UpdateRepository

class AppContainer(context: Context) {
    val appContext = context.applicationContext
    val database: GroveDatabase = GroveDatabase.create(appContext)
    val settingsStore = SettingsStore(appContext)
    val imageStore = ImageStore(appContext)
    val catalog = CareGuideCatalog(appContext)
    val changelogCatalog = ChangelogCatalog(appContext)
    val pestGuideCatalog = PestGuideCatalog(appContext)
    val pestImageCatalog = PestImageCatalog(appContext)
    val propagationCatalog = PropagationCatalog(appContext)
    val alerts = ApiAlertCenter()
    val plantRepository = PlantRepository(database.plantDao(), imageStore)
    val identificationRepository = IdentificationRepository(settingsStore, imageStore, catalog, alerts)
    val weatherRepository = WeatherRepository(settingsStore, alerts)
    val backupRepository = BackupRepository(appContext, database, settingsStore, imageStore)
    val updateRepository = UpdateRepository(appContext)
    val showcasePdfExporter = ShowcasePdfExporter(appContext)
}
