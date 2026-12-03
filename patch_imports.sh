sed -i 's/import androidx.compose.ui.draw.rotate/import androidx.compose.ui.draw.scale\nimport androidx.compose.ui.draw.alpha\nimport androidx.compose.ui.draw.rotate/g' app/src/main/java/com/example/presentation/components/VinylPlayerView.kt

sed -i 's/import androidx.compose.foundation.clickable/import androidx.compose.foundation.clickable\nimport androidx.compose.foundation.gestures.detectTapGestures\nimport androidx.compose.ui.input.pointer.pointerInput/g' app/src/main/java/com/example/presentation/screens/VideoScreen.kt
