package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.domain.changelog.ChangelogParser
import com.grove.plantcare.domain.pests.PestGuideParser
import com.grove.plantcare.domain.pests.PestGuideSearch
import com.grove.plantcare.domain.propagation.PropagationLookup
import com.grove.plantcare.domain.propagation.PropagationParser
import com.grove.plantcare.domain.update.VersionCompare
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Test
import java.io.File

class GroveV12FeaturesTest {
    private fun asset(name: String): String {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
        )
        val file = candidates.firstOrNull { it.exists() }
        assertThat(file).isNotNull()
        return file!!.readText()
    }

    @Test
    fun changelogAssetParsesNewestFirstWithRequiredVersions() {
        val entries = ChangelogParser.parse(asset("changelog.json"))
        assertThat(entries.map { it.version }).containsExactly("1.3.0", "1.2.0", "1.1.0", "1.0.0").inOrder()
        assertThat(entries.map { it.date }).containsExactly("2027-01-01", "2026-12-28", "2026-12-24", "2026-12-23").inOrder()
        entries.forEach { entry ->
            assertThat(entry.highlights).isNotEmpty()
            entry.highlights.forEach { assertThat(it).isNotEmpty() }
        }
        assertThat(ChangelogParser.containsVersion(entries, "v1.2.0")).isTrue()
        assertThat(ChangelogParser.containsVersion(entries, "1.1.0")).isTrue()
        assertThat(ChangelogParser.containsVersion(entries, "1.0.0")).isTrue()
        assertThat(entries.first().versionLabel).isEqualTo("v1.3.0")
    }

    @Test
    fun changelogIncludesTheInstalledAppVersion() {
        val entries = ChangelogParser.parse(asset("changelog.json"))
        val installed = BuildConfig.VERSION_NAME.removeSuffix("-debug")
        assertThat(installed).isEqualTo("1.3.0")
        assertThat(ChangelogParser.containsVersion(entries, installed)).isTrue()
        assertThat(BuildConfig.VERSION_CODE).isEqualTo(5)
    }

    @Test
    fun changelogParserSortsOutOfOrderInputNewestFirst() {
        val json = """
            [
              {"version":"1.0.0","date":"2026-12-23","highlights":["Initial"]},
              {"version":"v1.2.0","date":"2026-12-28","highlights":["New"]},
              {"version":"1.1.0","date":"2026-12-24","highlights":["Middle"]}
            ]
        """.trimIndent()
        val entries = ChangelogParser.parse(json)
        assertThat(entries.map { VersionCompare.normalize(it.version) })
            .containsExactly("1.2.0", "1.1.0", "1.0.0").inOrder()
    }

    @Test
    fun pestGuideAssetParsesWithSymptomsAndTreatments() {
        val guides = PestGuideParser.parse(asset("pest_guides.json"))
        assertThat(guides.size).isAtLeast(8)
        assertThat(guides.size).isAtMost(10)
        assertThat(guides.map { it.id }.toSet()).hasSize(guides.size)
        val names = guides.map { it.name }
        assertThat(names).containsAtLeast(
            "Spider mites",
            "Fungus gnats",
            "Mealybugs",
            "Aphids",
            "Scale insects",
            "Whiteflies",
            "Thrips",
        )
        guides.forEach { guide ->
            assertThat(guide.name).isNotEmpty()
            assertThat(guide.summary).isNotEmpty()
            assertThat(guide.symptoms).isNotEmpty()
            assertThat(guide.howToSpot).isNotEmpty()
            assertThat(guide.treatments).isNotEmpty()
            assertThat(guide.prevention).isNotEmpty()
        }
    }

    @Test
    fun pestGuideSearchFiltersByNameAliasSymptomAndHost() {
        val guides = PestGuideParser.parse(asset("pest_guides.json"))
        assertThat(PestGuideSearch.filter(guides, "")).hasSize(guides.size)
        assertThat(PestGuideSearch.filter(guides, "   ")).hasSize(guides.size)
        assertThat(PestGuideSearch.filter(guides, "spider").map { it.name }).containsExactly("Spider mites")
        assertThat(PestGuideSearch.filter(guides, "GREENFLY").map { it.name }).containsExactly("Aphids")
        assertThat(PestGuideSearch.filter(guides, "webbing").map { it.name }).contains("Spider mites")
        assertThat(PestGuideSearch.filter(guides, "honeydew").map { it.name })
            .containsAtLeast("Mealybugs", "Aphids", "Scale insects", "Whiteflies")
        assertThat(PestGuideSearch.filter(guides, "no-such-pest-xyz")).isEmpty()
        assertThat(PestGuideSearch.filter(guides, "mites webbing").map { it.name }).containsExactly("Spider mites")
    }

    private data class CareSpecies(
        val scientificName: String = "",
        val commonName: String = "",
        val aliases: List<String> = emptyList(),
    )

    private fun careSpecies(): List<CareSpecies> {
        val type = object : TypeToken<List<CareSpecies>>() {}.type
        return Gson().fromJson(asset("care_guides.json"), type)
    }

    @Test
    fun everyCareGuideSpeciesHasSpeciesSpecificPropagation() {
        val library = PropagationParser.parse(asset("propagation_guides.json"))
        val species = careSpecies()
        assertThat(species).isNotEmpty()
        val missing = species.filter { plant ->
            val guide = PropagationLookup.find(library, plant.scientificName, plant.commonName)
            !guide.speciesSpecific || guide.scientificName != plant.scientificName
        }.map { it.scientificName }
        assertThat(missing).isEmpty()

        library.guides.forEach { guide ->
            assertThat(guide.method).isNotEmpty()
            assertThat(guide.bestSeason).isNotEmpty()
            assertThat(guide.steps).isNotEmpty()
            assertThat(guide.expectations).isNotEmpty()
        }
        assertThat(library.guides.map { it.scientificName }.toSet())
            .containsExactlyElementsIn(species.map { it.scientificName }.toSet())
    }

    @Test
    fun propagationLookupMatchesAliasesAndFallsBackForUnknownPlants() {
        val library = PropagationParser.parse(asset("propagation_guides.json"))
        val monstera = PropagationLookup.find(library, "Monstera deliciosa", "Monstera")
        assertThat(monstera.speciesSpecific).isTrue()
        assertThat(monstera.method).contains("node")

        val byAlias = PropagationLookup.find(library, "", "Devil's ivy")
        assertThat(byAlias.scientificName).isEqualTo("Epipremnum aureum")

        val byGenus = PropagationLookup.find(library, "Monstera dubia", "")
        assertThat(byGenus.speciesSpecific).isTrue()
        assertThat(byGenus.scientificName).startsWith("Monstera")

        val unknown = PropagationLookup.find(library, "", "Unknown")
        assertThat(unknown.speciesSpecific).isFalse()
        assertThat(unknown.steps).isNotEmpty()
        assertThat(unknown.method).isEqualTo(library.fallback.method)

        val blank = PropagationLookup.find(library, "", "")
        assertThat(blank.speciesSpecific).isFalse()

        val custom = PropagationLookup.find(library, "Zzz customii", "My custom plant")
        assertThat(custom.speciesSpecific).isFalse()
        assertThat(custom.expectations).isNotEmpty()
    }
}
