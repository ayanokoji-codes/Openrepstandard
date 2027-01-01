package com.example.engine

import com.example.data.BodyLandmark
import com.example.data.JointPoint
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark

object MlKitPoseMapper {

    fun toNormalizedLandmarks(
        pose: Pose,
        imageWidth: Int,
        imageHeight: Int,
        mirrorX: Boolean
    ): Map<BodyLandmark, JointPoint> {
        if (imageWidth <= 0 || imageHeight <= 0) return emptyMap()
        val result = mutableMapOf<BodyLandmark, JointPoint>()

        mapLandmark(pose, PoseLandmark.NOSE, BodyLandmark.NOSE, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.LEFT_SHOULDER, BodyLandmark.LEFT_SHOULDER, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.RIGHT_SHOULDER, BodyLandmark.RIGHT_SHOULDER, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.LEFT_ELBOW, BodyLandmark.LEFT_ELBOW, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.RIGHT_ELBOW, BodyLandmark.RIGHT_ELBOW, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.LEFT_WRIST, BodyLandmark.LEFT_WRIST, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.RIGHT_WRIST, BodyLandmark.RIGHT_WRIST, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.LEFT_HIP, BodyLandmark.LEFT_HIP, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.RIGHT_HIP, BodyLandmark.RIGHT_HIP, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.LEFT_KNEE, BodyLandmark.LEFT_KNEE, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.RIGHT_KNEE, BodyLandmark.RIGHT_KNEE, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.LEFT_ANKLE, BodyLandmark.LEFT_ANKLE, imageWidth, imageHeight, mirrorX, result)
        mapLandmark(pose, PoseLandmark.RIGHT_ANKLE, BodyLandmark.RIGHT_ANKLE, imageWidth, imageHeight, mirrorX, result)

        return result
    }

    private fun mapLandmark(
        pose: Pose,
        mlKitType: Int,
        bodyLandmark: BodyLandmark,
        imageWidth: Int,
        imageHeight: Int,
        mirrorX: Boolean,
        out: MutableMap<BodyLandmark, JointPoint>
    ) {
        val lm = pose.getPoseLandmark(mlKitType) ?: return
        val nx = (lm.position.x / imageWidth.toFloat()).coerceIn(0f, 1f)
        val ny = (lm.position.y / imageHeight.toFloat()).coerceIn(0f, 1f)
        out[bodyLandmark] = JointPoint(
            x = if (mirrorX) 1f - nx else nx,
            y = ny,
            score = lm.inFrameLikelihood.coerceIn(0f, 1f)
        )
    }
}
