package com.example.ui.components

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.BodyLandmark
import com.example.data.JointPoint
import com.example.engine.MlKitPoseMapper
import com.example.ui.theme.Emerald500
import com.example.ui.theme.OledBlack
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.delay

@Composable
fun TestVideoPosePreview(
    videoUri: Uri?,
    onVideoPicked: (Uri?) -> Unit,
    onPoseDetected: (Map<BodyLandmark, JointPoint>, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onVideoPicked(uri)
    }

    if (videoUri == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .background(Slate900)
                .border(1.dp, Slate800, RoundedCornerShape(20.dp))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VideoFile,
                    contentDescription = null,
                    tint = Emerald500,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Test Video Mode",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Pick a local .mp4 or .webm workout clip to analyze reps and tune thresholds without live camera.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        pickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.testTag("pick_test_video_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Emerald500,
                        contentColor = OledBlack
                    )
                ) {
                    Text(stringResource(R.string.action_pick_video))
                }
            }
        }
        return
    }

    val poseDetector = remember {
        val options = PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
        PoseDetection.getClient(options)
    }

    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var isProcessingFrame by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
            } catch (_: Exception) {
            }
            poseDetector.close()
        }
    }

    LaunchedEffect(videoUri, isPlaying, textureViewRef) {
        while (isPlaying) {
            val tv = textureViewRef
            if (tv != null && tv.isAvailable && !isProcessingFrame) {
                val bmp = tv.bitmap
                if (bmp != null) {
                    isProcessingFrame = true
                    val input = InputImage.fromBitmap(bmp, 0)
                    poseDetector.process(input)
                        .addOnSuccessListener { pose ->
                            val map = MlKitPoseMapper.toNormalizedLandmarks(
                                pose = pose,
                                imageWidth = bmp.width,
                                imageHeight = bmp.height,
                                mirrorX = false
                            )
                            onPoseDetected(map, System.currentTimeMillis())
                        }
                        .addOnCompleteListener {
                            bmp.recycle()
                            isProcessingFrame = false
                        }
                }
            }
            delay(65L) // ~15 FPS video sampling keeps CPU cool & responsive
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    textureViewRef = tv
                    tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            try {
                                mediaPlayerRef?.release()
                                val mp = MediaPlayer().apply {
                                    setDataSource(context, videoUri)
                                    setSurface(Surface(surface))
                                    isLooping = true
                                    setOnPreparedListener {
                                        start()
                                        isPlaying = true
                                    }
                                    prepareAsync()
                                }
                                mediaPlayerRef = mp
                            } catch (_: Exception) {
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            try {
                                mediaPlayerRef?.release()
                            } catch (_: Exception) {
                            }
                            mediaPlayerRef = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                }
            }
        )

        // Compact floating playback controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Slate900.copy(alpha = 0.85f),
                shape = CircleShape
            ) {
                IconButton(
                    onClick = {
                        val mp = mediaPlayerRef ?: return@IconButton
                        if (mp.isPlaying) {
                            mp.pause()
                            isPlaying = false
                        } else {
                            mp.start()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.testTag("video_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        tint = Emerald500
                    )
                }
            }
            Surface(
                color = Slate900.copy(alpha = 0.85f),
                shape = CircleShape
            ) {
                IconButton(
                    onClick = {
                        pickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.testTag("video_replace_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoFile,
                        contentDescription = "Choose another video",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
