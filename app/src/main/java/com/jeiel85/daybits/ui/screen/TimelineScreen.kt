package com.jeiel85.daybits.ui.screen

import android.widget.Toast
import kotlin.OptIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.jeiel85.daybits.data.model.Clip
import com.jeiel85.daybits.ui.navigation.NavRoutes
import com.jeiel85.daybits.ui.viewmodel.MergeState
import com.jeiel85.daybits.ui.viewmodel.VlogViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import android.net.Uri


@OptIn(UnstableApi::class)
@Composable
fun TimelineScreen(
    navController: NavController,
    viewModel: VlogViewModel
) {
    val context = LocalContext.current
    
    val selectedDate by viewModel.selectedDate.collectAsState()
    val clips by viewModel.clipsForSelectedDate.collectAsState()
    val story by viewModel.storyForSelectedDate.collectAsState()
    val recordedDates by viewModel.recordedDates.collectAsState()
    val mergeStatus by viewModel.mergeStatus.collectAsState()
    val exportStatus by viewModel.exportStatus.collectAsState()

    // 비디오 재생을 위한 다이얼로그 상태
    var activeVideoPath by remember { mutableStateOf<String?>(null) }

    // Toast 알림 처리 (Export 완료 등)
    LaunchedEffect(exportStatus) {
        exportStatus?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearExportStatus()
        }
    }

    // 캘린더 날짜 생성을 위한 도우미 (최근 14일)
    val dateList = remember {
        val list = mutableListOf<String>()
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        for (i in 0 until 14) {
            list.add(sdf.format(cal.time))
            cal.add(Calendar.DATE, -1)
        }
        list
    }

    val backgroundGradient = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface
        )
    )

    Scaffold(
        topBar = {
            TopAppBarTimeline(
                onSettingsClicked = { navController.navigate(NavRoutes.SETTINGS) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(NavRoutes.CAMERA) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.AddAPhoto,
                    contentDescription = "비디오 조각 찍기"
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(backgroundGradient)
        ) {
            // 1. 날짜 가로 스크롤 바
            HorizontalDateSelector(
                dateList = dateList,
                selectedDate = selectedDate,
                recordedDates = recordedDates,
                onDateSelected = { viewModel.selectDate(it) }
            )
            
            Divider(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // 2. 일일 브이로그 컴파일 및 재생 카드
            DailyVlogSection(
                clips = clips,
                storyPath = story?.filePath,
                mergeStatus = mergeStatus,
                onCompileClick = { viewModel.compileDailyVlog() },
                onPlayClick = { activeVideoPath = story?.filePath },
                onSaveToGalleryClick = { story?.filePath?.let { viewModel.exportVlogToGallery(it) } },
                onClearMergeState = { viewModel.clearMergeStatus() }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 3. 기록된 비디오 조각(클립) 리스트
            Text(
                text = "오늘의 기억 조각들 (${clips.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (clips.isEmpty()) {
                EmptyStateSection()
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(clips, key = { _, item -> item.id }) { index, clip ->
                        ClipItemCard(
                            clip = clip,
                            index = index,
                            totalCount = clips.size,
                            onPlayClick = { activeVideoPath = clip.filePath },
                            onDeleteClick = { viewModel.deleteClip(clip) },
                            onMoveUp = { viewModel.moveClipUp(index) },
                            onMoveDown = { viewModel.moveClipDown(index) }
                        )
                    }
                }
            }
        }
    }

    // 비디오 플레이어 팝업 다이얼로그
    activeVideoPath?.let { path ->
        VideoPlayerDialog(
            videoPath = path,
            onDismiss = { activeVideoPath = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBarTimeline(
    onSettingsClicked: () -> Unit
) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = "DayBits",
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.5.sp
            )
        },
        actions = {
            IconButton(onClick = onSettingsClicked) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "설정",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = Color.Transparent
        )
    )
}

@Composable
fun HorizontalDateSelector(
    dateList: List<String>,
    selectedDate: String,
    recordedDates: List<String>,
    onDateSelected: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(dateList) { dateStr ->
            val isSelected = dateStr == selectedDate
            val hasRecords = recordedDates.contains(dateStr)
            
            // 날짜 파싱
            val dayOfMonth = dateStr.substring(8, 10)
            val month = dateStr.substring(5, 7)
            
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary 
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                    )
                    .clickable { onDateSelected(dateStr) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .width(42.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${month}/${dayOfMonth}",
                    fontSize = 11.sp,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Light
                )
                Text(
                    text = dayOfMonth,
                    fontSize = 16.sp,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.ExtraBold
                )
                
                // 비디오 클립이 기록되어 있으면 아래 작은 닷(Dot) 노출
                if (hasRecords) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else MaterialTheme.colorScheme.primary)
                    )
                } else {
                    Spacer(modifier = Modifier.size(6.dp))
                }
            }
        }
    }
}

@Composable
fun DailyVlogSection(
    clips: List<Clip>,
    storyPath: String?,
    mergeStatus: MergeState,
    onCompileClick: () -> Unit,
    onPlayClick: () -> Unit,
    onSaveToGalleryClick: () -> Unit,
    onClearMergeState: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "오늘의 일기 비디오",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "하루의 모든 조각들을 이어 붙인 한 편의 영화",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
                
                Icon(
                    imageVector = Icons.Default.MovieFilter,
                    contentDescription = "영화",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            // 병합 완료(Vlog 스토리) 비디오가 존재하는 경우
            if (storyPath != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPlayClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "재생")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("영화 재생")
                    }

                    Button(
                        onClick = onSaveToGalleryClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Icon(imageVector = Icons.Default.SaveAlt, contentDescription = "갤러리 저장")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("갤러리 저장")
                    }
                }
            } else {
                // 병합 비디오가 존재하지 않고 클립이 있는 경우
                if (clips.isNotEmpty()) {
                    when (mergeStatus) {
                        is MergeState.Idle -> {
                            Button(
                                onClick = onCompileClick,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Text("조각들 합쳐서 영화 만들기 (Compile)")
                            }
                        }
                        is MergeState.Merging -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                                Text("비디오 인코딩 및 합치기 진행 중...", fontSize = 14.sp)
                            }
                        }
                        is MergeState.Success -> {
                            // 리로드 대기 상태
                            Text("컴파일 성공! 완료 버튼을 눌러 불러오세요.", fontSize = 14.sp)
                            Button(onClick = onClearMergeState) {
                                Text("비디오 불러오기")
                            }
                        }
                        is MergeState.Error -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("오류 발생: ${mergeStatus.message}", color = Color.Red, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(onClick = onClearMergeState) {
                                    Text("다시 시도")
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "오늘 촬영된 비디오 조각이 아직 없습니다. 아래 우측 촬영 버튼을 눌러주세요!",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
fun ClipItemCard(
    clip: Clip,
    index: Int,
    totalCount: Int,
    onPlayClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 재생 아이콘 썸네일 대용
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable { onPlayClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayCircleOutline,
                    contentDescription = "비디오 보기",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 클립 기본 정보
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = clip.title ?: "조각 비디오 #${index + 1}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = String.format(Locale.getDefault(), "길이: %.1f초", clip.durationMs / 1000f),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 위/아래 순서 조정 컨트롤러
            IconButton(
                onClick = onMoveUp,
                enabled = index > 0
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = "위로 이동",
                    tint = if (index > 0) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f)
                )
            }
            
            IconButton(
                onClick = onMoveDown,
                enabled = index < totalCount - 1
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = "아래로 이동",
                    tint = if (index < totalCount - 1) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f)
                )
            }

            // 삭제 버튼
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "삭제",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun EmptyStateSection() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.VideoCameraFront,
                contentDescription = "기록 비어있음",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
            Text(
                text = "오늘은 아직 녹화된 순간이 없습니다.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "하루의 조각들을 지금 수집해 보세요!",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerDialog(
    videoPath: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    
    // ExoPlayer 초기화
    val exoPlayer: ExoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    LaunchedEffect(videoPath) {
        val file = File(videoPath)
        val mediaItem = MediaItem.fromUri(Uri.fromFile(file))
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView<PlayerView>(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // 닫기 플로팅 버튼
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "플레이어 닫기",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
