package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.domain.model.AppTheme
import com.example.presentation.screens.ThemePickerDialog
import com.example.presentation.theme.LiquidGlassTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun theme_picker_screenshot() {
    composeTestRule.setContent {
      LiquidGlassTheme(appTheme = AppTheme.AQUA_GLASS) {
        ThemePickerDialog(
          currentTheme = AppTheme.AQUA_GLASS,
          onThemeSelected = {},
          onDismiss = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/theme_picker.png")
  }
}
