package com.termux.app
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ==================== 主题数据 ====================

private data class ThemeItem(
    val name: String,
    val emoji: String,
    val previewColor: Color,
    val isGradient: Boolean = false,
    val gradientColors: List<Color> = emptyList()
)

private val themeList = listOf(
    ThemeItem("深色", "🌙", Color(0xFF1E1E1E)),
    ThemeItem("浅色", "☀️", Color(0xFFFAFAFA)),
    ThemeItem("蓝色", "🌊", Color(0xFF1976D2)),
    ThemeItem("绿色", "🌿", Color(0xFF388E3C)),
    ThemeItem("红色", "🔴", Color(0xFFD32F2F)),
    ThemeItem("紫色", "🟣", Color(0xFF7B1FA2)),
    ThemeItem("橙色", "🟠", Color(0xFFF57C00)),
    ThemeItem("彩虹", "🌈", Color.Transparent, isGradient = true,
        gradientColors = listOf(
            Color(0xFFE53935), Color(0xFFFFA726), Color(0xFFFFEB3B),
            Color(0xFF66BB6A), Color(0xFF42A5F5), Color(0xFF7E57C2)
        ))
)

// ==================== 主 Composable ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawerThemeContent(
    currentTheme: String = "深色",
    onThemeSelected: (String) -> Unit = {}
) {
    var selectedTheme by remember { mutableStateOf(currentTheme) }
    var showPreview by remember { mutableStateOf(false) }

    val rainbowBrush = remember {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFE53935), Color(0xFFFFA726), Color(0xFFFFEB3B),
                Color(0xFF66BB6A), Color(0xFF42A5F5), Color(0xFF7E57C2)
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // ===== 顶部标题区 =====
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "🎨",
                fontSize = 36.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(
                "主题设置",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "选择你喜欢的终端主题",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Compose 版开发中 ✨",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // ===== 主题列表 =====
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(themeList.size) { index ->
                val theme = themeList[index]
                ThemeCard(
                    theme = theme,
                    selected = selectedTheme == theme.name,
                    rainbowBrush = rainbowBrush,
                    onClick = {
                        selectedTheme = theme.name
                        onThemeSelected(theme.name)
                    }
                )
            }

            // ===== 底部预留 =====
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🔧 更多主题", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "自定义主题、导入主题等功能即将上线",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

// ==================== 主题卡片 ====================

@Composable
private fun ThemeCard(
    theme: ThemeItem,
    selected: Boolean,
    rainbowBrush: Brush,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = if (selected)
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        tonalElevation = if (selected) 4.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 颜色预览块
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (theme.isGradient)
                            Modifier.background(rainbowBrush)
                        else
                            Modifier.background(theme.previewColor)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(theme.emoji, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.width(14.dp))

            // 名称
            Text(
                theme.name,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            // 选中指示
            if (selected) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==================== 便捷入口（与 About 一致风格） ====================

fun createThemeComposeView(
    context: android.content.Context,
    onThemeSelected: (String) -> Unit = {}
): ComposeView {
    return ComposeView(context).apply {
        setContent {
            MaterialTheme {
                DrawerThemeContent(onThemeSelected = onThemeSelected)
            }
        }
    }
}
