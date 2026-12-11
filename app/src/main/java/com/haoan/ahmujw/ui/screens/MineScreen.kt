package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.ui.auth.LoginChannel
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.state.SubRoute
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    overlayBackdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    preferLightHeaderInk: Boolean,
    onNavigateSubWithBounds: (SubRoute, Rect?, Float) -> Unit,
    onOpenLogin: (LoginChannel) -> Unit,
    onLogout: (Boolean) -> Unit
) {
    val headerInk = if (preferLightHeaderInk) Color.White else MaterialTheme.colorScheme.onBackground
    val sectionLabelInk = if (preferLightHeaderInk) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant
    val headerShadow = if (useGlassOnPage && preferLightHeaderInk) {
        Shadow(Color.Black.copy(alpha = 0.42f), Offset(0f, 2f), 8f)
    } else null

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showAuthSelectorSheet by remember { mutableStateOf(false) }

    var gearBounds by remember { mutableStateOf<Rect?>(null) }
    var electiveBounds by remember { mutableStateOf<Rect?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar with ONLY the circular blurred Gear icon button on the right (no text)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "我的",
                        style = TextStyle(
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = headerInk,
                            shadow = headerShadow
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    GlassCircleButton(
                        onClick = { onNavigateSubWithBounds(SubRoute.SETTINGS, gearBounds, 21f) },
                        backdrop = backdrop,
                        glassLevel = effectiveGlass,
                        themeMode = preferences.themeMode,
                        size = 42.dp,
                        modifier = Modifier.onGloballyPositioned { gearBounds = it.boundsInRoot() }
                    ) {
                        Icon(
                            imageVector = AhmuIcons.Gear,
                            contentDescription = "设置",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Student identity card
            item {
                val loggedIn = preferences.userDisplayName.isNotBlank()
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 24.dp,
                    onClick = if (!loggedIn || preferences.sessionExpired) {
                        { onOpenLogin(LoginChannel.JWWX_MOBILE) }
                    } else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            val monogram = preferences.userDisplayName.firstOrNull()?.toString() ?: "安"
                            Text(
                                text = monogram,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (loggedIn) preferences.userDisplayName else "点击登录教务账号",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            val subInfo = if (loggedIn) {
                                listOf(preferences.userCode, preferences.userDepart)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                            } else {
                                "使用统一身份认证授权同步"
                            }
                            Text(
                                text = subInfo,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (preferences.lastSyncEpochMs > 0L) {
                                val syncTimeText = remember(preferences.lastSyncEpochMs) {
                                    Instant.ofEpochMilli(preferences.lastSyncEpochMs)
                                        .atZone(ZoneId.systemDefault())
                                        .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "最近同步 $syncTimeText",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Standalone non-home entry
            item {
                GlassCard(
                    modifier = Modifier.onGloballyPositioned { electiveBounds = it.boundsInRoot() },
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 22.dp,
                    onClick = { onNavigateSubWithBounds(SubRoute.ELECTIVE, electiveBounds, 22f) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "选课开放状态",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = AhmuIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Merged Service Authorization section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "服务授权",
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = sectionLabelInk,
                            shadow = headerShadow
                        ),
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                    )
                    GlassCard(
                        backdrop = backdrop,
                        glassLevel = effectiveGlass,
                        themeMode = preferences.themeMode,
                        useGlassOnCard = useGlassOnPage,
                        cornerRadius = 22.dp,
                        onClick = { showAuthSelectorSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "教务服务授权",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "手机版课表同步 · 电脑版 WebVPN / 校园网直连",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = AhmuIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Circular blurred Logout button placed bottom-right just above the floating nav capsule
        GlassCircleButton(
            onClick = { showLogoutDialog = true },
            backdrop = overlayBackdrop ?: backdrop,
            glassLevel = effectiveGlass,
            themeMode = preferences.themeMode,
            size = 46.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 84.dp)
        ) {
            Icon(
                imageVector = AhmuIcons.Logout,
                contentDescription = "退出登录",
                tint = AhmuColors.DangerRed,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showAuthSelectorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAuthSelectorSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "服务授权",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                AuthOptionRow(
                    title = "手机版教务登录",
                    subtitle = "同步课表、成绩、空教室与校内考试",
                    onClick = {
                        showAuthSelectorSheet = false
                        onOpenLogin(LoginChannel.JWWX_MOBILE)
                    }
                )
                AuthOptionRow(
                    title = "电脑版教务授权（校外 WebVPN）",
                    subtitle = "同步培养计划、校外考试与校历",
                    onClick = {
                        showAuthSelectorSheet = false
                        onOpenLogin(LoginChannel.JWGL_WEBVPN)
                    }
                )
                AuthOptionRow(
                    title = "电脑版教务授权（校园网直连）",
                    subtitle = "校内网络快速直连登录",
                    onClick = {
                        showAuthSelectorSheet = false
                        onOpenLogin(LoginChannel.JWGL_DIRECT)
                    }
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出当前账号") },
            text = { Text("可选择仅退出登录并保留本地离线课表，或清空全部缓存。") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    onLogout(true)
                }) {
                    Text("退出并清空缓存", color = AhmuColors.DangerRed)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showLogoutDialog = false }) {
                        Text("取消")
                    }
                    TextButton(onClick = {
                        showLogoutDialog = false
                        onLogout(false)
                    }) {
                        Text("保留离线数据")
                    }
                }
            }
        )
    }
}

@Composable
private fun AuthOptionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = AhmuIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
