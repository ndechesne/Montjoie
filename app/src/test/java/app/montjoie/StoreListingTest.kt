package app.montjoie

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The About section must show exactly the store's short description, in every language. */
class StoreListingTest {
    // Unit tests run with the app module as working directory.
    private val res = File("src/main/res")
    private val metadata = File("../fastlane/metadata/android")

    private fun aboutBody(valuesDir: String): String {
        val xml = File(res, "$valuesDir/strings.xml").readText()
        val raw = Regex("""<string name="about_body">(.*?)</string>""").find(xml)!!.groupValues[1]
        return raw
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("\\'", "'").replace("\\\"", "\"")
            .replace(Regex("""\\u([0-9A-Fa-f]{4})""")) { it.groupValues[1].toInt(16).toChar().toString() }
    }

    private fun shortDescription(locale: String) =
        File(metadata, "$locale/short_description.txt").readText().trimEnd('\n')

    @Test
    fun englishAboutMatchesStore() {
        assertEquals(shortDescription("en-US"), aboutBody("values"))
    }

    @Test
    fun frenchAboutMatchesStore() {
        assertEquals(shortDescription("fr-FR"), aboutBody("values-fr"))
    }
}
