package com.sahbiai.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.sceneview.SceneView
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader

/**
 * Full-screen Filament renderer for the generated, animated Assiliano GLB.
 * The CI workflow creates assets/models/assiliano.glb before the Android build.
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
