package com.sahbiai.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.sceneview.SceneView
import io.github.sceneview.rememberModelInstance

/**
 * Real-time glTF/GLB avatar renderer backed by Filament.
 *
 * [modelLocation] can be an app asset path such as
 * "models/assiliano.glb", or a supported remote/file/content URI.
 * Keep this separate from the old Canvas avatar until the final
 * rigged character asset has been selected and tested on-device.
 */
@Composable
fun Assiliano3DStage(
    modelLocation: String,
    modifier: Modifier = Modifier,
    modelHeightMeters: Float = 1.65f
) {
    SceneView(modifier = modifier) {
        rememberModelInstance(modelLoader, modelLocation)?.let { instance ->
            ModelNode(
                modelInstance = instance,
                scaleToUnits = modelHeightMeters,
                autoAnimate = false
            )
        }
    }
}
