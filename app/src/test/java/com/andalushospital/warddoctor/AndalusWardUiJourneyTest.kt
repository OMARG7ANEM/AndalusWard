package com.andalushospital.warddoctor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.andalushospital.warddoctor.data.model.ColorPalettePref
import com.andalushospital.warddoctor.data.model.ThemeModePref
import com.andalushospital.warddoctor.ui.WardViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Automated Hands-On User Journey & Visual Screenshot Test:
 * Launches the real MainActivity with full Room DB + Al-Andalus demo dataset,
 * walks through every core ward doctor workflow (Floor Board, Room Grid, Filter Sheet,
 * Patient Chart + Tabs, Vitals Round, Ward Calculators, Ward Radar, Handover, Settings, Dark & Light modes),
 * asserts zero crashes, and renders full-resolution PNG screenshots when ANDALUS_SHOT_DIR is set.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class AndalusWardUiJourneyTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun navTabMatcher(label: String): SemanticsMatcher =
        hasText(label, substring = false) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun captureScreen(name: String) {
        val outDirPath = System.getenv("ANDALUS_SHOT_DIR") ?: return
        composeRule.waitForIdle()
        val outDir = File(outDirPath).apply { mkdirs() }
        composeRule.activityRule.scenario.onActivity { activity ->
            val rootView: View = activity.window.decorView.rootView
            val w = rootView.width.coerceAtLeast(1)
            val h = rootView.height.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            rootView.draw(canvas)
            FileOutputStream(File(outDir, "$name.png")).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()
        }
    }

    private fun waitUntilDemoLoaded() {
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("501", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun fullWardDoctorUserJourney_darkWarmPixelAndLightModes() {
        val vm = ViewModelProvider(composeRule.activity)[WardViewModel::class.java]
        vm.setColorPalette(ColorPalettePref.WARM_ESPRESSO)
        vm.setThemeMode(ThemeModePref.DARK)

        waitUntilDemoLoaded()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()

        // 1. Floor Board (Dark - Warm Pixel)
        assertTrue(composeRule.onAllNodesWithText("5th Floor").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("AI Voice / Scan").fetchSemanticsNodes().isNotEmpty())
        captureScreen("01_floor_board_dark")

        // 2. Toggle Room Grid Map & inspect Room 505 OB/GYN Chart (Rh-, LMP->GA/EDD, OB History!)
        composeRule.onNodeWithContentDescription("Switch List / Room Map").performClick()
        composeRule.waitForIdle()
        captureScreen("02_room_grid_dark")

        // Tap Room 505 (OB/GYN demo patient with O- Rh Negative + GA/EDD + Gravida/CS)
        composeRule.onNode(hasText("505", substring = false)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText("Room 505", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Chart / OR", substring = true)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("OB / GYN", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Rh NEGATIVE", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("13_obgyn_chart_dark")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // Back to List view
        composeRule.onNodeWithContentDescription("Switch List / Room Map").performClick()
        composeRule.waitForIdle()

        // 3. Open Patient Chart (Room 501) and walk through all tabs
        composeRule.onNode(hasText("501", substring = false)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText("Room 501", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("WhatsApp Dr").fetchSemanticsNodes().isNotEmpty())
        captureScreen("04_patient_chart_timeline_dark")

        composeRule.onNode(hasText("Vitals (", substring = true)).performClick()
        composeRule.waitForIdle()
        captureScreen("05_patient_chart_vitals_dark")

        composeRule.onNode(hasText("Sheets (", substring = true)).performClick()
        composeRule.waitForIdle()
        captureScreen("06_patient_chart_sheets_dark")

        composeRule.onNode(hasText("Orders (", substring = true)).performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasText("Chart / OR", substring = true)).performClick()
        composeRule.waitForIdle()

        // Go Back to Floor Board
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // 4. Switch to Vitals Round Bottom Tab (disambiguated by Role.Tab!)
        composeRule.onNode(navTabMatcher("Vitals")).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Vitals Round").fetchSemanticsNodes().isNotEmpty())
        captureScreen("07_vitals_round_dark")

        // 5. Switch to To-Do / Ward Radar Bottom Tab
        composeRule.onNode(navTabMatcher("To-Do")).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Ward Radar").fetchSemanticsNodes().isNotEmpty())
        captureScreen("08_ward_radar_dark")

        composeRule.onNode(hasText("Paper (", substring = true)).performClick()
        composeRule.waitForIdle()
        captureScreen("09_paper_radar_dark")

        // 6. Switch to Handover Bottom Tab & launch Ward Calculators Sheet
        composeRule.onNode(navTabMatcher("Handover")).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Receive Shift Handover").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Ward Calculators & 3 AM Protocols").fetchSemanticsNodes().isNotEmpty())
        captureScreen("10_handover_dark")

        composeRule.onNodeWithText("Ward Calculators & 3 AM Protocols").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("OB / EDD", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("14_ward_calculators_dark")
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // 7. Open Settings & verify AI Setup + Appearance Palettes
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Clinical AI Setup", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("11_settings_dark")

        // 8. Switch to Light Mode (Clinical Teal) and capture Floor Board in Light Mode!
        vm.setColorPalette(ColorPalettePref.CLINICAL_TEAL)
        vm.setThemeMode(ThemeModePref.LIGHT)
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(navTabMatcher("Floor")).performClick()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        captureScreen("12_floor_board_light")
    }
}
