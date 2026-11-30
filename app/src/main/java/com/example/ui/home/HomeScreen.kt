package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.SportsGolf
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraAngle
import com.example.model.GeometryMath
import com.example.model.SwingSession
import com.example.model.SwingSourceType
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.LaserCyan
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    userDisplayName: String?,
    sessions: List<SwingSession>,
    savedSpotsCount: Int,
    activeFilter: CameraAngle?,
    isImporting: Boolean,
    syncErrorMessage: String?,
    onFilterSelected: (CameraAngle?) -> Unit,
    onImportVideoClick: () -> Unit,
    onRecordSwingClick: () -> Unit,
    onOpenCompareMode: () -> Unit,
    onOpenCoachChat: () -> Unit,
    onOpenImageStudio: () -> Unit,
    onOpenSwing3D: () -> Unit,
    onOpenCourseMap: () -> Unit,
    onOpenGolfTips: () -> Unit,
    onSignOutClick: () -> Unit,
    onLaunchPractice: (CameraAngle) -> Unit,
    onOpenSession: (SwingSession) -> Unit,
    onDeleteSession: (SwingSession) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<SwingSession?>(null) }

    val filteredSessions = remember(sessions, activeFilter) {
        if (activeFilter == null) sessions else sessions.filter { it.cameraAngle == activeFilter }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            HomeHeader(
                                userDisplayName = userDisplayName,
                                onOpenCoachChat = onOpenCoachChat,
                                onSignOutClick = onSignOutClick,
                            )
                        }
                        if (!syncErrorMessage.isNullOrBlank()) {
                            item { SyncErrorBanner(message = syncErrorMessage) }
                        }
                        item {
                            HeroActionCard(
                                onImportVideoClick = onImportVideoClick,
                                onRecordSwingClick = onRecordSwingClick,
                                onOpenCompareMode = onOpenCompareMode,
                            )
                        }
                        item {
                            ProToolsSection(
                                savedSpotsCount = savedSpotsCount,
                                onOpenGolfTips = onOpenGolfTips,
                                onOpenSwing3D = onOpenSwing3D,
                                onOpenCourseMap = onOpenCourseMap,
                                onOpenImageStudio = onOpenImageStudio,
                            )
                        }
                        item {
                            PracticeModelsSection(onLaunchPractice = onLaunchPractice)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            SessionsSectionHeader(
                                totalCount = filteredSessions.size,
                                activeFilter = activeFilter,
                                onFilterSelected = onFilterSelected,
                            )
                        }
                        if (filteredSessions.isEmpty()) {
                            item { EmptySessionsCard() }
                        } else {
                            items(filteredSessions, key = { it.id }) { session ->
                                SessionCard(
                                    session = session,
                                    onClick = { onOpenSession(session) },
                                    onDeleteClick = { pendingDelete = session },
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        HomeHeader(
                            userDisplayName = userDisplayName,
                            onOpenCoachChat = onOpenCoachChat,
                            onSignOutClick = onSignOutClick,
                        )
                    }
                    if (!syncErrorMessage.isNullOrBlank()) {
                        item { SyncErrorBanner(message = syncErrorMessage) }
                    }
                    item {
                        HeroActionCard(
                            onImportVideoClick = onImportVideoClick,
                            onRecordSwingClick = onRecordSwingClick,
                            onOpenCompareMode = onOpenCompareMode,
                        )
                    }
                    item {
                        ProToolsSection(
                            savedSpotsCount = savedSpotsCount,
                            onOpenGolfTips = onOpenGolfTips,
                            onOpenSwing3D = onOpenSwing3D,
                            onOpenCourseMap = onOpenCourseMap,
                            onOpenImageStudio = onOpenImageStudio,
                        )
                    }
                    item {
                        PracticeModelsSection(onLaunchPractice = onLaunchPractice)
                    }
                    item {
                        SessionsSectionHeader(
                            totalCount = filteredSessions.size,
                            activeFilter = activeFilter,
                            onFilterSelected = onFilterSelected,
                        )
                    }
                    if (filteredSessions.isEmpty()) {
                        item { EmptySessionsCard() }
                    } else {
                        items(filteredSessions, key = { it.id }) { session ->
                            SessionCard(
                                session = session,
                                onClick = { onOpenSession(session) },
                                onDeleteClick = { pendingDelete = session },
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }

        if (isImporting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PineObsidian.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PineSurfaceElevated,
                    border = BorderStroke(1.dp, PineBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = FairwayEmerald,
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            text = "Preparing swing video...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete swing session?") },
            text = {
                Text("Remove \"${session.title}\" and all drawn plane lines from your cloud library?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSession(session)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HomeHeader(
    userDisplayName: String?,
    onOpenCoachChat: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.SportsGolf,
                    contentDescription = null,
                    tint = FairwayEmerald,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = FairwayEmerald,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = userDisplayName?.takeIf { it.isNotBlank() }?.let { "Cloud · $it" }
                            ?: stringResource(R.string.tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onOpenCoachChat,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.7f)),
                modifier = Modifier.testTag("home_coach_chat_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Open Gemini Coach",
                        tint = FairwayEmerald,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Coach",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            IconButton(
                onClick = onSignOutClick,
                modifier = Modifier.testTag("home_sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = stringResource(R.string.action_sign_out),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SyncErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun ProToolsSection(
    savedSpotsCount: Int,
    onOpenGolfTips: () -> Unit,
    onOpenSwing3D: () -> Unit,
    onOpenCourseMap: () -> Unit,
    onOpenImageStudio: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Studio Suite",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProToolTile(
                title = "Golf Tips",
                subtitle = "AI swing fixes",
                accent = FairwayEmerald,
                icon = Icons.Filled.Lightbulb,
                testTag = "home_golf_tips_button",
                onClick = onOpenGolfTips,
                modifier = Modifier.weight(1f),
            )
            ProToolTile(
                title = "3D Plane",
                subtitle = "Orbit arc",
                accent = LaserCyan,
                icon = Icons.Filled.ViewInAr,
                testTag = "home_3d_plane_button",
                onClick = onOpenSwing3D,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProToolTile(
                title = "AI Visuals",
                subtitle = "Create & edit",
                accent = TourGold,
                icon = Icons.Filled.AutoFixHigh,
                testTag = "home_image_studio_button",
                onClick = onOpenImageStudio,
                modifier = Modifier.weight(1f),
            )
            ProToolTile(
                title = "Ranges",
                subtitle = if (savedSpotsCount > 0) "$savedSpotsCount pinned" else "Course map",
                accent = FairwayEmerald,
                icon = Icons.Filled.Map,
                testTag = "home_course_map_button",
                onClick = onOpenCourseMap,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProToolTile(
    title: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = modifier.testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HeroActionCard(
    onImportVideoClick: () -> Unit,
    onRecordSwingClick: () -> Unit,
    onOpenCompareMode: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, PineBorder),
        color = PineSurfaceElevated,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_golf_hero_banner_1796055919863),
                contentDescription = "Illuminated driving range swing analysis studio",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                PineObsidian.copy(alpha = 0.25f),
                                PineObsidian.copy(alpha = 0.78f),
                                PineObsidian.copy(alpha = 0.96f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = FairwayEmerald.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "FRAME-BY-FRAME · DUAL COMPARE · GEMINI COACH",
                        style = TelemetryTextStyle,
                        color = FairwayEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Analyze every plane & angle",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text(
                        text = "Draw swing plane lines, measure 3-point spine angles, scrub frame-by-frame, or sync two swings side-by-side.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD0DDD5),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onImportVideoClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FairwayEmerald,
                            contentColor = PineObsidian,
                        ),
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_video_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_import_video),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onRecordSwingClick,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PineObsidian.copy(alpha = 0.65f),
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("record_swing_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = TourGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_record_swing),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    onClick = onOpenCompareMode,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, TourGold.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compare_two_swings_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Compare,
                            contentDescription = null,
                            tint = TourGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Side-by-Side Comparison Mode (Sync 2 Videos)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeModelsSection(
    onLaunchPractice: (CameraAngle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.section_practice_drills),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PracticeModelCard(
                title = "Down-the-Line",
                subtitle = "Shaft plane & spine tilt",
                badge = "DTL",
                accent = FairwayEmerald,
                testTag = "practice_dtl_card",
                onClick = { onLaunchPractice(CameraAngle.DOWN_THE_LINE) },
                modifier = Modifier.weight(1f),
            )
            PracticeModelCard(
                title = "Face-On",
                subtitle = "Sway walls & head box",
                badge = "FO",
                accent = LaserCyan,
                testTag = "practice_fo_card",
                onClick = { onLaunchPractice(CameraAngle.FACE_ON) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PracticeModelCard(
    title: String,
    subtitle: String,
    badge: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = modifier.testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = accent.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = badge,
                        style = TelemetryTextStyle,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Filled.PlayCircleOutline,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SessionsSectionHeader(
    totalCount: Int,
    activeFilter: CameraAngle?,
    onFilterSelected: (CameraAngle?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.section_saved_swings),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "$totalCount saved",
                style = TelemetryTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = activeFilter == null,
                onClick = { onFilterSelected(null) },
                label = { Text(stringResource(R.string.filter_all)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
            CameraAngle.entries.forEach { angle ->
                FilterChip(
                    selected = activeFilter == angle,
                    onClick = { onFilterSelected(angle) },
                    label = { Text(angle.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SessionCard(
    session: SwingSession,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val dateStr = remember(session.updatedAtMs) {
        SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(Date(session.updatedAtMs))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_card_${session.id}")
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (session.sourceType == SwingSourceType.VIDEO_FILE) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = session.club.shortCode,
                    style = TelemetryTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = if (session.sourceType == SwingSourceType.VIDEO_FILE) {
                        FairwayEmerald
                    } else {
                        LaserCyan
                    },
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = session.cameraAngle.badge,
                            style = TelemetryTextStyle,
                            color = TourGold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Straighten,
                            contentDescription = null,
                            tint = FairwayEmerald,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${session.annotations.size} lines",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = GeometryMath.formatTimecode(session.durationMs),
                        style = TelemetryTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (session.notes.isNotBlank()) {
                    Text(
                        text = session.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("delete_session_${session.id}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptySessionsCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Straighten,
                    contentDescription = null,
                    tint = FairwayEmerald,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = stringResource(R.string.empty_sessions_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.empty_sessions_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
