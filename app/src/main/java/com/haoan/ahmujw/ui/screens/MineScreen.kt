package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.ui.auth.LoginChannel
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.state.SubRoute
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MineScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    hasWallpaperOnPage: Boolean,
    onNavigateSub: (SubRoute) -> Unit,
    onOpenLogin: (LoginChannel) -> Unit,
    onLogout: (Boolean) -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val headerInk = if (isDark || (hasWallpaperOnPage && preferences.bgBrightness < 0.65f)) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    var showLogoutDialog by remember { mutableStateOf(false) }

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
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = headerInk,
                        modifier = Modifier.weight(1f)
                    )
                    GlassCircleButton(
                        onClick = { onNavigateSub(SubRoute.SETTINGS) },
                        backdrop = backdrop,
                        glassLevel = effectiveGlass,
                        themeMode = preferences.themeMode,
                        size = 42.dp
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

            // Non-Home items only
            item {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 22.dp,
                    onClick = { onNavigateSub(SubRoute.ELECTIVE) }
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

            item {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 22.dp,
                    onClick = { onOpenLogin(LoginChannel.JWGL_WEBVPN) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "电脑版教务授权 (WebVPN)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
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

            item {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 22.dp,
                    onClick = { onOpenLogin(LoginChannel.JWGL_DIRECT) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "电脑版教务授权 (校园网直连)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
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

        // Circular blurred Logout button placed bottom-right just above the floating nav capsule
        GlassCircleButton(
            onClick = { showLogoutDialog = true },
            backdrop = backdrop,
            glassLevel = effectiveGlass,
            themeMode = preferences.themeMode,
            size = 46.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 96.dp)
        ) {
            Icon(
                imageVector = AhmuIcons.Logout,
                contentDescription = "退出登录",
                tint = AhmuColors.DangerRed,
                modifier = Modifier.size(20.dp)
            )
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
