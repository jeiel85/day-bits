package com.jeiel85.daybits.ui.screen

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import java.util.Locale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.NavController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.jeiel85.daybits.domain.usecase.ClipFinalizePolicy
import com.jeiel85.daybits.ui.viewmodel.VlogViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executor

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraCaptureScreen(
    navController: NavController,
    viewModel: VlogViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // 권한 요청 상태 관리
    val permissionState = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
    )

    LaunchedEffect(Unit) {
        if (!permissionState.allPermissionsGranted) {
            permissionState.launchMultiplePermissionRequest()
        }
    }

    if (permissionState.allPermissionsGranted) {
        CameraPreviewContent(
            context = context,
            lifecycleOwner = lifecycleOwner,
            viewModel = viewModel,
            onCaptureCompleted = {
                navController.popBackStack()
            },
            onClose = {
                navController.popBackStack()
            }
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "카메라와 마이크 권한이 필요합니다.",
                    color = Color.White,
                    fontSize = 16.sp
                )
                Button(
                    onClick = { permissionState.launchMultiplePermissionRequest() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("권한 요청하기")
                }
            }
        }
    }
}

@SuppressLint("RestrictedApi")
@Composable
fun CameraPreviewContent(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    viewModel: VlogViewModel,
    onCaptureCompleted: () -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val recordingDuration by viewModel.recordingDuration.collectAsState()

    val previewView = remember { PreviewView(context) }
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    
    // 녹화 관련 상태들
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableStateOf(0f) }
    
    val videoCaptureState = remember {
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HD))
            .build()
        VideoCapture.withOutput(recorder)
    }

    // 카메라 프리뷰 연결 및 생명주기 바인딩
    LaunchedEffect(cameraProviderFuture) {
        val cameraProvider = cameraProviderFuture.get()
        val preview = Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
        }

        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                videoCaptureState
            )
        } catch (exc: Exception) {
            Log.e("CameraCaptureScreen", "Use case binding failed", exc)
        }
    }

    // 타이머 및 자동 정지 루프
    LaunchedEffect(isRecording) {
        if (isRecording) {
            elapsedSeconds = 0f
            while (isRecording && elapsedSeconds < recordingDuration) {
                delay(100)
                elapsedSeconds += 0.1f
            }
            if (isRecording) {
                // 한계 시간 도달 시 자동 중지
                activeRecording?.stop()
                activeRecording = null
                isRecording = false
                // DB 갱신 딜레이 고려한 대기 후 컴플리트 처리
                delay(500)
                onCaptureCompleted()
            }
        }
    }

    // 녹화 시작 함수
    fun startVideoRecording() {
        // Fix the clip's day at the moment recording starts (see VlogViewModel.generateNewClipFile).
        val recordDate = viewModel.getTodayDateString()
        val file = viewModel.generateNewClipFile(recordDate)
        val outputOptions = FileOutputOptions.Builder(file).build()

        isRecording = true
        
        try {
            activeRecording = videoCaptureState.output
                .prepareRecording(context, outputOptions)
                .apply {
                    // 오디오(녹음) 기능 활성화
                    withAudioEnabled()
                }
                .start(ContextCompat.getMainExecutor(context)) { recordEvent ->
                    when (recordEvent) {
                        is VideoRecordEvent.Start -> {
                            Log.d("CameraCaptureScreen", "Recording started")
                        }
                        is VideoRecordEvent.Finalize -> {
                            isRecording = false
                            val durationNanos = recordEvent.recordingStats.recordedDurationNanos
                            if (recordEvent.error == VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE) {
                                Toast.makeText(context, "저장 공간이 부족해 촬영이 중단되었습니다.", Toast.LENGTH_LONG).show()
                            }
                            if (ClipFinalizePolicy.shouldKeep(recordEvent.error, file.length(), durationNanos)) {
                                val durationMs = durationNanos / 1_000_000L
                                viewModel.saveClip(
                                    dateStr = recordDate,
                                    filePath = file.absolutePath,
                                    durationMs = durationMs,
                                    title = "Clip $recordDate"
                                )
                                Log.d("CameraCaptureScreen", "Recording saved: ${file.absolutePath} ($durationMs ms, error=${recordEvent.error})")
                            } else {
                                activeRecording = null
                                // Don't leave an unusable partial file behind in the clips folder.
                                viewModel.deleteOrphanClipFile(file.absolutePath)
                                Log.e("CameraCaptureScreen", "Recording failed: ${recordEvent.error}", recordEvent.cause)
                            }
                        }
                    }
                }
        } catch (e: SecurityException) {
            isRecording = false
            Log.e("CameraCaptureScreen", "Permission lack during recording", e)
        } catch (e: IllegalStateException) {
            // Camera not bound yet (binding failed or still in progress) or a recording is
            // already active: reset the UI instead of crashing the app.
            isRecording = false
            Log.e("CameraCaptureScreen", "Cannot start recording", e)
            Toast.makeText(context, "카메라를 준비하지 못했습니다. 다시 시도해 주세요.", Toast.LENGTH_SHORT).show()
        }
    }

    // 화면을 벗어나면(뒤로가기·회전 등) 진행 중인 녹화를 정상 종료해 파일을 마무리한다.
    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            activeRecording = null
        }
    }

    // 녹화 중지 함수
    fun stopVideoRecording() {
        activeRecording?.stop()
        activeRecording = null
        isRecording = false
        scope.launch {
            delay(500)
            onCaptureCompleted()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 카메라 프리뷰 화면
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // 상단 닫기 버튼 및 타이틀 정보
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isRecording) {
                        activeRecording?.stop()
                        activeRecording = null
                        isRecording = false
                    }
                    onClose()
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "닫기",
                    tint = Color.White
                )
            }
            
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isRecording) "RECORDING" else "READY",
                    color = if (isRecording) Color.Red else Color.Green,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        // 하단 조작 컨트롤 및 시간 프로그레스 바
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 시간 경과 진행률 표시 바
            if (isRecording) {
                val progress = elapsedSeconds / recordingDuration
                val animatedProgress by animateFloatAsState(targetValue = progress, label = "progress")
                
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = String.format(Locale.getDefault(), "%.1fs / %ds", elapsedSeconds, recordingDuration),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .width(200.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color.Red,
                        trackColor = Color.White.copy(alpha = 0.3f),
                    )
                }
            } else {
                Text(
                    text = "원버튼 탭으로 ${recordingDuration}초 동안 촬영됩니다",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp
                )
            }

            // 촬영 버튼
            Box(
                modifier = Modifier.size(90.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isRecording) {
                    // 녹화 중지 버튼
                    IconButton(
                        onClick = { stopVideoRecording() },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "녹화 중지",
                            tint = Color.Red,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                } else {
                    // 녹화 시작 버튼
                    IconButton(
                        onClick = { startVideoRecording() },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.Red)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FiberManualRecord,
                            contentDescription = "녹화 시작",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
            }
        }
    }
}
