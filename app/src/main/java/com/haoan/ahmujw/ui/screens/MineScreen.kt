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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.state.SubRoute
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MineScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    preferLightHeaderInk: Boolean,
    hiddenSourceRoute: SubRoute? = null,
    onNavigateSubWithBounds: (SubRoute, Rect?, Float, (@Composable () -> Unit)?) -> Unit,
    onOpenLogin: () -> Unit,
    onLogout: (Boolean) -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val headerInk = if (preferLightHeaderInk) Color.White else MaterialTheme.colorScheme.onBackground
    val subInk = headerInk.copy(alpha = 0.78f)
    val headerShadow = if (preferLightHeaderInk) {
        Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)
    } else null

    val loggedIn = preferences.userDisplayName.isNotBlank()
    var showLogoutDialog by remember { mutableStateOf(false) }

    var gearBounds by remember { mutableStateOf<Rect?>(null) }
    var electiveBounds by remember { mutableStateOf<Rect?>(null) }

    // Safe sibling scroll backdrop: captures cards scrolling UNDERNEATH Gear & Logout buttons without cycling
    val mineScrollBackdrop = rememberLayerBackdrop()
    val mineButtonBackdrop: com.kyant.backdrop.Backdrop = if (backdrop != null) {
        com.kyant.backdrop.backdrops.rememberCombinedBackdrop(backdrop, mineScrollBackdrop)
    } else {
        mineScrollBackdrop
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(mineScrollBackdrop)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(end = 52.dp)) {
                    Text(
                        text = "我的",
                        style = TextStyle(
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = headerInk,
                            shadow = headerShadow
                        )
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    val subtitleText = when {
                        !loggedIn -> "登录一次，课表、成绩与培养计划全部自动同步"
                        preferences.sessionExpired -> "登录已过期，重新验证后即可恢复同步"
                        else -> "已连上安医教务，课表成绩随时查 ✨"
                    }
                    Text(
                        text = subtitleText,
                        style = TextStyle(
                            fontSize = 13.sp,
                            color = subInk,
                            shadow = headerShadow
                        )
                    )
                }
            }

            // Minimalist student identity card (zero extra status prompts unless re-login is actually needed)
            item {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 24.dp,
                    onClick = if (!loggedIn || preferences.sessionExpired) onOpenLogin else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                    "通过学校统一身份认证一次登录，自动同步全部数据"
                                }
                                Text(
                                    text = subInfo,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (loggedIn && preferences.lastSyncEpochMs > 0L) {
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

                        if (!loggedIn) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable(onClick = onOpenLogin)
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "统一身份认证登录",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (preferences.sessionExpired) {
                            Spacer(modifier = Modifier.height(13.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(AhmuColors.AccentBlue)
                                )
                                Spacer(modifier = Modifier.width(9.dp))
                                Text(
                                    text = "登录已过期，点此重新登录",
                                    fontSize = 13.5.sp,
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
                }
            }

            // Standalone non-home entry
            item {
                val electiveBody: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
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
                GlassCard(
                    modifier = Modifier
                        .onGloballyPositioned { electiveBounds = it.boundsInRoot() }
                        .alpha(if (hiddenSourceRoute == SubRoute.ELECTIVE) 0f else 1f),
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 22.dp,
                    onClick = { onNavigateSubWithBounds(SubRoute.ELECTIVE, electiveBounds, 22f, electiveBody) }
                ) {
                    electiveBody()
                }
            }
        }

        // Top-right Gear floating Liquid Glass button
        val gearBody: @Composable () -> Unit = {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = AhmuIcons.Gear,
                    contentDescription = "设置",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        GlassCircleButton(
            onClick = { onNavigateSubWithBounds(SubRoute.SETTINGS, gearBounds, 22f, gearBody) },
            backdrop = mineButtonBackdrop,
            glassLevel = effectiveGlass,
            themeMode = preferences.themeMode,
            size = 44.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = 16.dp)
                .onGloballyPositioned { gearBounds = it.boundsInRoot() }
                .alpha(if (hiddenSourceRoute == SubRoute.SETTINGS) 0f else 1f)
        ) {
            gearBody()
        }

        // Bottom-right Logout floating Liquid Glass button (shown when logged in)
        if (loggedIn) {
            GlassCircleButton(
                onClick = { showLogoutDialog = true },
                backdrop = mineButtonBackdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                size = 46.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 92.dp)
            ) {
                Icon(
                    imageVector = AhmuIcons.Logout,
                    contentDescription = "退出登录",
                    tint = AhmuColors.DangerRed,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showLogoutDialog) {
        Dialog(
            onDismissRequest = { showLogoutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val dialogShape = RoundedCornerShape(28.dp)
            val dialogShadowColor = if (isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF0F172A).copy(alpha = 0.14f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softBoxShadow(
                            shape = dialogShape,
                            blurRadius = 24.dp,
                            offsetY = 8.dp,
                            color = dialogShadowColor
                        )
                        .drawBackdrop(
                            backdrop = mineScrollBackdrop,
                            shape = { dialogShape },
                            effects = {
                                colorControls(brightness = if (isDark) -0.04f else 0.14f, saturation = 1.45f)
                                val mb = com.haoan.ahmujw.ui.components.GlassStyle.menuBlur * 32f.dp.toPx()
                                if (mb > 0.5f) blur(mb)
                                lens(16f.dp.toPx(), 32f.dp.toPx(), depthEffect = true)
                            },
                            highlight = null,
                            shadow = null,
                            onDrawSurface = {
                                drawRect(if (isDark) Color(0xFF14171D).copy(0.76f) else Color.White.copy(0.84f))
                            }
                        )
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "退出当前账号",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "退出后会清除本机登录凭据与网页登录痕迹，可选择保留离线课表或清空全部缓存。",
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(AhmuColors.DangerRed)
                                .clickable {
                                    showLogoutDialog = false
                                    onLogout(true)
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("退出并清空缓存", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { showLogoutDialog = false }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("取消", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .clickable {
                                        showLogoutDialog = false
                                        onLogout(false)
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("保留离线数据", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
