package com.termux.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.app.theme.*
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawerThemeContent(
    prefs: ThemePrefs,
    onPrefsChange: (ThemePrefs) -> Unit,
    onConfirm: () -> Unit = {}
) {
    var selectedTabIndex by remember { mutableStateOf(0) }
    val tabs = listOf(
        "配色" to Icons.Default.Palette,
        "外观" to Icons.Default.DarkMode,
        "形状" to Icons.Default.RoundedCorner,
        "纹理" to Icons.Default.Texture,
        "动效" to Icons.Default.Animation
    )

    val scheme = prefs.getColorScheme()
    val primary = scheme.primary
    val onSurface = scheme.onSurface
    val surface = scheme.surface
    val surfaceVar = surface.copy(alpha = 0.6f)

    val corner = prefs.cornerRadius
    val borderW = prefs.borderWidth
    val cornerShape = RoundedCornerShape(corner.dp)
    val smallShape = RoundedCornerShape((corner * 0.5f).toInt().dp)
    val tabRadius = (corner * 0.625f).toInt().coerceIn(6, 16)
    val tabShape = RoundedCornerShape(tabRadius.dp)

    val borderColor = onSurface.copy(alpha = 0.12f)
    val selBorderColor = primary.copy(alpha = 0.8f)

    val S = ThemeSpacings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surface)
            .then(Modifier.textureOverlay(prefs.getTexture(), onSurface))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = S.pageHorizontal),
        verticalArrangement = Arrangement.spacedBy(S.sectionGap)
    ) {
        Spacer(Modifier.height(S.pageTop))
        Text("主题配置", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        Text("自定义你的视觉体验", fontSize = 11.sp, color = onSurface.copy(alpha = 0.6f))

        // ── 顶部子Tab栏 ──
        Surface(shape = cornerShape, color = surfaceVar, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = S.tabBarPadH, vertical = S.tabBarPadV),
                horizontalArrangement = Arrangement.spacedBy(S.itemGap)
            ) {
                tabs.forEachIndexed { index, (title, icon) ->
                    val isSel = selectedTabIndex == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(tabShape)
                            .background(if (isSel) primary else Color.Transparent)
                            .then(Modifier.globalBorder(borderW, if (isSel) primary else borderColor, tabRadius))
                            .clickable { selectedTabIndex = index }
                            .padding(vertical = S.tabInnerV, horizontal = S.tabInnerH),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, modifier = Modifier.size(12.dp), tint = if (isSel) Color.White else onSurface.copy(alpha = 0.7f))
                            Spacer(Modifier.width(2.dp))
                            Text(title, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (isSel) Color.White else onSurface.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        }

        // ── 子Tab内容（带全局动效） ──
        AnimatedContent(
            targetState = selectedTabIndex to prefs.motionStyle,
            transitionSpec = {
                getMotionEnterTransition(prefs.motionStyle) togetherWith getMotionExitTransition(prefs.motionStyle)
            },
            label = "tab_switch"
        ) { (index, _) ->
            when (index) {
                0 -> ColorTabPaint(prefs, onPrefsChange, primary, onSurface, surfaceVar, cornerShape, borderW, borderColor, selBorderColor)
                1 -> AppearanceTabContent(prefs, onPrefsChange, primary, onSurface, surfaceVar, cornerShape, borderW, borderColor)
                2 -> ShapeTabContent(prefs, onPrefsChange, primary, onSurface, surfaceVar, cornerShape, smallShape)
                3 -> TextureTabContent(prefs, onPrefsChange, primary, onSurface, surfaceVar, cornerShape, borderW, borderColor, selBorderColor)
                4 -> MotionTabContent(prefs, onPrefsChange, primary, onSurface, surfaceVar, cornerShape, smallShape, borderW, borderColor)
            }
        }

        HorizontalDivider(color = onSurface.copy(alpha = 0.1f))
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            TextButton(onClick = { onPrefsChange(ThemePrefs()) }) {
                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("恢复默认", fontSize = 12.sp, color = onSurface.copy(alpha = 0.7f))
            }
        }
        Spacer(Modifier.height(S.pageBottom))
    }
}

/* ═══════════════════════════════════════════
   配色 Tab
   ═══════════════════════════════════════════ */
@Composable
private fun ColorTabPaint(
    prefs: ThemePrefs, onPrefsChange: (ThemePrefs) -> Unit,
    primary: Color, onSurface: Color, bg: Color, shape: RoundedCornerShape,
    borderW: Float, borderColor: Color, selBorderColor: Color
) {
    val S = ThemeSpacings
    GlobalCard(prefs = prefs, onSurface = onSurface, containerColor = bg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(S.cardInner), verticalArrangement = Arrangement.spacedBy(S.sectionGap)) {
            Text("选择配色方案", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
            Column(verticalArrangement = Arrangement.spacedBy(S.itemGap)) {
                presetSchemes.keys.toList().chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(S.itemGap)) {
                        row.forEach { name ->
                            val s = presetSchemes[name]!!
                            val isSel = name == prefs.colorSchemeName
                            Box(
                                modifier = Modifier
                                    .weight(1f).height(S.itemHeight)
                                    .clip(shape)
                                    .background(if (isSel) s.primary else s.primary.copy(alpha = 0.15f))
                                    .then(Modifier.globalBorder(prefs.borderWidth, if (isSel) selBorderColor else borderColor, prefs.cornerRadius))
                                    .clickable { onPrefsChange(prefs.copy(colorSchemeName = name)) }
                                    .padding(horizontal = S.itemInnerH),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(name, fontSize = 11.sp, color = if (isSel) Color.White else onSurface, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════
   外观 Tab
   ═══════════════════════════════════════════ */
@Composable
private fun AppearanceTabContent(
    prefs: ThemePrefs, onPrefsChange: (ThemePrefs) -> Unit,
    primary: Color, onSurface: Color, bg: Color, shape: RoundedCornerShape,
    borderW: Float, borderColor: Color
) {
    val S = ThemeSpacings
    GlobalCard(prefs = prefs, onSurface = onSurface, containerColor = bg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(S.cardInner), verticalArrangement = Arrangement.spacedBy(S.sectionGap)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column {
                    Text("深色模式", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = onSurface)
                    Text("切换深色/浅色主题", fontSize = 10.sp, color = onSurface.copy(alpha = 0.6f))
                }
                Switch(checked = prefs.darkMode, onCheckedChange = { onPrefsChange(prefs.copy(darkMode = it)) })
            }
        }
    }
}

/* ═══════════════════════════════════════════
   形状 Tab
   ═══════════════════════════════════════════ */
@Composable
private fun ShapeTabContent(
    prefs: ThemePrefs, onPrefsChange: (ThemePrefs) -> Unit,
    primary: Color, onSurface: Color, bg: Color,
    shape: RoundedCornerShape, smallShape: RoundedCornerShape
) {
    val S = ThemeSpacings
    val corner = prefs.cornerRadius
    val borderW = prefs.borderWidth
    val previewShape = RoundedCornerShape(corner.dp)
    val previewHeight = (48 + corner * 0.3f).dp

    GlobalCard(prefs = prefs, onSurface = onSurface, containerColor = bg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(S.cardInner), verticalArrangement = Arrangement.spacedBy(16.dp)) {

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("圆角大小", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                Text("${corner}dp", fontSize = 12.sp, color = primary, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(previewHeight)
                    .clip(previewShape).background(primary.copy(alpha = 0.18f))
                    .border(borderW.dp, primary.copy(alpha = 0.6f), previewShape),
                contentAlignment = Alignment.Center
            ) { Text("预览", fontSize = 12.sp, color = primary, fontWeight = FontWeight.Medium) }

            Slider(
                value = corner.toFloat(), onValueChange = { onPrefsChange(prefs.copy(cornerRadius = it.toInt())) },
                valueRange = 0f..40f, steps = 9, modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary, inactiveTrackColor = primary.copy(alpha = 0.2f))
            )
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                (0..40 step 4).forEach { Text("$it", fontSize = 9.sp, color = onSurface.copy(alpha = 0.5f)) }
            }

            HorizontalDivider(color = onSurface.copy(alpha = 0.08f))

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("边框厚度", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                Text("${String.format("%.1f", borderW)}dp", fontSize = 12.sp, color = primary, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = borderW, onValueChange = { onPrefsChange(prefs.copy(borderWidth = it)) },
                valueRange = 0f..6f, steps = 11, modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary, inactiveTrackColor = primary.copy(alpha = 0.2f))
            )
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                listOf("0", "0.5", "1", "1.5", "2", "2.5", "3", "3.5", "4", "4.5", "5", "5.5", "6").forEach {
                    Text(it, fontSize = 9.sp, color = onSurface.copy(alpha = 0.5f))
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════
   纹理 Tab
   ═══════════════════════════════════════════ */
@Composable
private fun TextureTabContent(
    prefs: ThemePrefs, onPrefsChange: (ThemePrefs) -> Unit,
    primary: Color, onSurface: Color, bg: Color, shape: RoundedCornerShape,
    borderW: Float, borderColor: Color, selBorderColor: Color
) {
    val S = ThemeSpacings
    val textures = listOf("无" to TextureStyle.None, "噪点" to TextureStyle.Noise, "网格" to TextureStyle.Grid, "波浪" to TextureStyle.Wave)
    GlobalCard(prefs = prefs, onSurface = onSurface, containerColor = bg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(S.cardInner), verticalArrangement = Arrangement.spacedBy(S.sectionGap)) {
            Text("背景纹理", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
            Column(verticalArrangement = Arrangement.spacedBy(S.itemGap)) {
                textures.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(S.itemGap)) {
                        row.forEach { (label, style) ->
                            val sel = prefs.getTexture() == style
                            Box(
                                modifier = Modifier
                                    .weight(1f).height(S.itemHeight)
                                    .clip(shape)
                                    .background(if (sel) primary else primary.copy(alpha = 0.15f))
                                    .then(Modifier.globalBorder(prefs.borderWidth, if (sel) selBorderColor else borderColor, prefs.cornerRadius))
                                    .clickable { onPrefsChange(prefs.copy(textureName = label)) }
                                    .padding(horizontal = S.itemInnerH),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontSize = 11.sp, color = if (sel) Color.White else onSurface, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════
   动效 Tab —— 全局动效偏好
   ═══════════════════════════════════════════ */
@Composable
private fun MotionTabContent(
    prefs: ThemePrefs,
    onPrefsChange: (ThemePrefs) -> Unit,
    primary: Color, onSurface: Color, bg: Color,
    shape: RoundedCornerShape, smallShape: RoundedCornerShape,
    borderW: Float, borderColor: Color
) {
    val S = ThemeSpacings
    val motions = listOf("弹入", "滑入", "淡入", "缩放")
    val currentMotion = prefs.motionStyle

    GlobalCard(prefs = prefs, onSurface = onSurface, containerColor = bg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(S.cardInner), verticalArrangement = Arrangement.spacedBy(S.sectionGap)) {
            Text("全局动效风格", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
            Text("选择后，界面切换将使用此动画", fontSize = 10.sp, color = onSurface.copy(alpha = 0.5f))

            // ── 4 个按钮 ──
            Column(verticalArrangement = Arrangement.spacedBy(S.itemGap)) {
                motions.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(S.itemGap)) {
                        row.forEach { name ->
                            val isSel = currentMotion == name
                            Box(
                                modifier = Modifier
                                    .weight(1f).height(S.itemHeight)
                                    .clip(shape)
                                    .background(if (isSel) primary else primary.copy(alpha = 0.15f))
                                    .then(Modifier.globalBorder(prefs.borderWidth, if (isSel) primary else borderColor, prefs.cornerRadius))
                                    .clickable { onPrefsChange(prefs.copy(motionStyle = name)) }
                                    .padding(horizontal = S.itemInnerH),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(name, fontSize = 11.sp, color = if (isSel) Color.White else primary, fontWeight = FontWeight.Medium)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            HorizontalDivider(color = onSurface.copy(alpha = 0.08f))

            // ── 预览区 ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(smallShape)
                    .background(bg.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                when (currentMotion) {
                    "弹入" -> SpringPreview(primary, smallShape)
                    "滑入" -> SlidePreview(primary, smallShape)
                    "淡入" -> FadePreview(primary, smallShape)
                    "缩放" -> ScalePreview(primary, smallShape)
                    else -> Text("点击上方按钮预览", fontSize = 11.sp, color = onSurface.copy(alpha = 0.4f))
                }
            }
        }
    }
}

/* ── 弹入：弹簧缩放 ── */
@Composable
private fun SpringPreview(color: Color, shape: RoundedCornerShape) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(animationSpec = spring(dampingRatio = 0.3f, stiffness = 300f), initialScale = 0.3f) + fadeIn(),
        exit = scaleOut(targetScale = 0.3f)
    ) {
        Box(Modifier.size(44.dp).clip(shape).background(color))
    }
}

/* ── 滑入：从右侧滑入 ── */
@Composable
private fun SlidePreview(color: Color, shape: RoundedCornerShape) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(animationSpec = tween(400)) { it } + fadeIn(),
        exit = slideOutHorizontally(animationSpec = tween(200)) { it }
    ) {
        Box(Modifier.size(44.dp).clip(shape).background(color))
    }
}

/* ── 淡入：透明度 ── */
@Composable
private fun FadePreview(color: Color, shape: RoundedCornerShape) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(600)),
        exit = fadeOut(animationSpec = tween(200))
    ) {
        Box(Modifier.size(44.dp).clip(shape).background(color))
    }
}

/* ── 缩放：从小到大 ── */
@Composable
private fun ScalePreview(color: Color, shape: RoundedCornerShape) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(animationSpec = tween(400, easing = FastOutSlowInEasing), initialScale = 0f),
        exit = scaleOut(animationSpec = tween(200), targetScale = 0f)
    ) {
        Box(Modifier.size(44.dp).clip(shape).background(color))
    }
}
