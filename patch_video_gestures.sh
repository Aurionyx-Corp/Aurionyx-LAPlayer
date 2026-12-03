sed -i 's/.clickable { areControlsVisible = !areControlsVisible }/.pointerInput(Unit) {\n                detectTapGestures(\n                    onTap = { areControlsVisible = !areControlsVisible },\n                    onDoubleTap = { viewModel.toggleCassetteMode() }\n                )\n            }/g' app/src/main/java/com/example/presentation/screens/VideoScreen.kt

sed -i '/.clickable(/,/),/d' app/src/main/java/com/example/presentation/components/CassettePlayerView.kt
