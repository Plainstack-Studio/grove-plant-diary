package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.data.backup.BackupSettings
import com.grove.plantcare.data.prefs.AppSettings
import org.junit.Test

class SettingsDefaultsAndBackupTest {
    @Test
    fun coldWeatherLocationAndZoneStartUnset() {
        val settings = AppSettings()
        assertThat(settings.locationName).isEmpty()
        assertThat(settings.latitude).isNull()
        assertThat(settings.longitude).isNull()
        assertThat(settings.usdaZone).isEmpty()
        assertThat(settings.hasLocation).isFalse()
        assertThat(settings.hasZone).isFalse()
        assertThat(settings.coldChecksReady).isFalse()
        assertThat(settings.location).isNull()
        assertThat(settings.zone).isNull()
    }

    @Test
    fun backupRoundTripKeepsBlankLocationAndZone() {
        val exported = BackupSettings.from(AppSettings())
        assertThat(exported.locationName).isEmpty()
        assertThat(exported.latitude).isNull()
        assertThat(exported.longitude).isNull()
        assertThat(exported.usdaZone).isEmpty()

        val restored = exported.toAppSettings()
        assertThat(restored.locationName).isEmpty()
        assertThat(restored.latitude).isNull()
        assertThat(restored.longitude).isNull()
        assertThat(restored.usdaZone).isEmpty()
        assertThat(restored.coldChecksReady).isFalse()
    }

    @Test
    fun backupRestoreDropsIncompleteCoordinates() {
        val restored = BackupSettings(
            locationName = "Sample City",
            latitude = 40.0,
            longitude = null,
            usdaZone = "  ",
        ).toAppSettings()

        assertThat(restored.locationName).isEmpty()
        assertThat(restored.latitude).isNull()
        assertThat(restored.longitude).isNull()
        assertThat(restored.usdaZone).isEmpty()
        assertThat(restored.coldChecksReady).isFalse()
    }

    @Test
    fun backupRestoreKeepsUserEnteredCityAndZone() {
        val restored = BackupSettings(
            locationName = " Sample City ",
            latitude = 40.0,
            longitude = -75.0,
            usdaZone = " 7a ",
        ).toAppSettings()

        assertThat(restored.locationName).isEqualTo("Sample City")
        assertThat(restored.latitude).isEqualTo(40.0)
        assertThat(restored.longitude).isEqualTo(-75.0)
        assertThat(restored.usdaZone).isEqualTo("7a")
        assertThat(restored.coldChecksReady).isTrue()
        assertThat(restored.location?.name).isEqualTo("Sample City")
        assertThat(restored.zone?.label).isEqualTo("7a")
    }
}
