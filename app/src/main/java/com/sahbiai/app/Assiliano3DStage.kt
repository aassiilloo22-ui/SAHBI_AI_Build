package com.sahbiai.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.sceneview.SceneView
import io.github.sceneview.math.Position
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader

/**
 * Full-screen Filament renderer for the generated, animated Assiliano GLB.
 * Explicitly centre the model bounds and start farther back so portrait screens
 * show the complete character instead of cropping the head or feet.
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
        cameraManipulator = rememberCameraManipulator(
            orbitHomePosition = Position(x = 0f, y = 0.25f, z = 3.5f),
            targetPosition = Position(x = 0f, y = 0f, z = 0f)
        )
    ) {
        modelInstance?.let { instance ->
            ModelNode(
                modelInstance = instance,
                scaleToUnits = 1.65f,
                centerOrigin = Position(x = 0f, y = 0f, z = 0f),
                autoAnimate = true
            )
        }
    }
}
