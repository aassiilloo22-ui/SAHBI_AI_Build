package com.sahbiai.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.sceneview.ModelNode
import io.github.sceneview.SceneView
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader

/**
 * Real Filament-backed 3D stage for Assiliano.
 *
 * Put the rigged character at:
 * app/src/main/assets/models/assiliano.glb
 *
 * This stage is intentionally not connected to the home screen until the
 * character asset is supplied and the experience is tested on the target phone.
 */
@Composable
fun Assiliano3DStage(
    modifier: Modifier = Modifier,
    modelPath: String = "models/assiliano.glb"
) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val modelInstance = rememberModelInstance(modelLoader, modelPath)

    SceneView(
        modifier = modifier,
        engine = engine,
        modelLoader = modelLoader,
        cameraManipulator = rememberCameraManipulator()
    ) {
        modelInstance?.let { instance ->
            ModelNode(
                modelInstance = instance,
                scaleToUnits = 1.65f,
                autoAnimate = true
            )
        }
    }
}
