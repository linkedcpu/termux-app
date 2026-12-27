package com.termux.app

import android.content.Context
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.BuildConfig
import kotlinx.coroutines.delay
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawerAboutContent(onClick: () -> Unit = {}) {
    val context = LocalContext.current

    var eggPhase by remember { mutableStateOf(0) }
    var displayText by remember { mutableStateOf("") }
    var terminalOutput by remember { mutableStateOf("") }
    var eggCount by remember { mutableStateOf(0) }
    var showCount by remember { mutableStateOf(false) }
    var cursorVisible by remember { mutableStateOf(true) }
    var rainbowMode by remember { mutableStateOf(false) }

    val rainbowBrush = remember {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFE53935),
                Color(0xFFFFA726),
                Color(0xFFFFEB3B),
                Color(0xFF66BB6A),
                Color(0xFF42A5F5),
                Color(0xFF7E57C2)
            )
        )
    }

    // 光标闪烁
    LaunchedEffect(eggPhase) {
        if (eggPhase == 1) {
            while (true) {
                cursorVisible = !cursorVisible
                delay(530L)
            }
        }
    }

    // 打字机
    LaunchedEffect(eggPhase) {
        if (eggPhase == 1) {
            rainbowMode = false
            val scripts = listOf(
                "cowsay 'Hello Termux'" to " _______________\n< Hello Termux >\n ---------------\n        \\   ^__^\n         \\  (oo)\\_______\n            (__)\\       )\\/\\\n                ||----w |\n                ||     ||",
                "fortune | cowsay" to "程序员的三大美德：\n懒惰、急躁、傲慢。\n    — Larry Wall",
                "echo \$PHILOSOPHY" to "\"代码如诗，终端即画布 🎨\"",
                "cat /dev/universe" to "✨ 宇宙已加载 42% ...\n答案是 42 ✨",
                "sudo make me-a-sandwich" to "🥪 好的老板，三明治做好了 🥪\n(你居然真的 sudo 了)",
                "neofetch --ascii" to "  🐧  >> Termux\n  📱  >> Android\n  🧠  >> 想象力满分\n  ⚡  >> 随时待命",
                "rm -rf /jokes" to "🗑️ 删除了所有烂笑话...\n(开玩笑的，别真的跑这个)",
                "curl wttr.in" to "  ☀️  Termux 天气\n  🌡️  永远 42°C\n  💨  风速：极快\n  🧠  体感：在编译",
            )
            val (cmd, output) = scripts.random()
            displayText = ""
            terminalOutput = ""
            for (i in cmd.indices) {
                displayText = "$ " + cmd.take(i + 1)
                delay((45 + Random.nextInt(-15, 25)).toLong())
            }
            delay(250L)

            // ★ 震动（无 deprecated 警告）
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(50)
            }

            // 播放通知音
            val notificationUri = Settings.System.DEFAULT_NOTIFICATION_URI
            MediaPlayer.create(context, notificationUri)?.start()

            terminalOutput = output
            eggPhase = 2
            eggCount++
            showCount = true
            if (eggCount >= 7) rainbowMode = true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                if (rainbowMode) "🌈" else "🚀",
                fontSize = 36.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            Text(
                if (rainbowMode) "Termux 彩虹版 ✨" else "关于 Termux",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                "终端 · 标签栏 · 收藏夹",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "定制构建 (Compose)",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 2.dp)
            )

            // 版本徽章
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .then(
                        if (rainbowMode) Modifier
                            .background(rainbowBrush, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                        else Modifier
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                    .clickable { showCount = !showCount }
            ) {
                Text(
                    "v${BuildConfig.VERSION_NAME}",
                    fontSize = 11.sp,
                    fontWeight = if (rainbowMode) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (rainbowMode) Color.White else MaterialTheme.colorScheme.primary
                )
            }

            if (showCount && eggCount > 0) {
                Text(
                    "🥚 已触发 $eggCount 次",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(
                        "构建信息",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
                    )
                    val buildInfoList: List<Pair<String, String>> = listOf(
                        "Kotlin" to BuildConfig.KOTLIN_VERSION,
                        "Compiler" to BuildConfig.COMPOSE_COMPILER_VERSION,
                        "BOM" to BuildConfig.COMPOSE_BOM_VERSION,
                        "AGP" to BuildConfig.AGP_VERSION,
                        "BuildTls" to BuildConfig.BUILD_TOOLS_VERSION,
                        "JDK" to BuildConfig.JDK_VERSION,
                    )
                    buildInfoList.forEach { (label, value) ->
                        AlignRow(label, value, bottomPadding = 4.dp)
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    AlignRow("时间", BuildConfig.BUILD_TIME, bottomPadding = 4.dp)
                    AlignRow("Variant", BuildConfig.TERMUX_PACKAGE_VARIANT, bottomPadding = 8.dp)
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 🥚 彩蛋按钮
            Button(
                onClick = {
                    if (eggPhase == 0 || eggPhase == 2) {
                        eggPhase = 1
                    } else {
                        eggPhase = 0
                        displayText = ""
                        terminalOutput = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    when (eggPhase) {
                        0 -> "🥚 运行脚本"
                        1 -> "⠋ 执行中..."
                        else -> "🔄 再来一次"
                    },
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (eggPhase > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = Color(0xFF1E1E1E),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        if (displayText.isNotEmpty() || eggPhase == 1) {
                            Text(
                                displayText + if (cursorVisible && eggPhase == 1) "▊" else "",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF4EC9B0),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        if (terminalOutput.isNotEmpty()) {
                            Text(
                                terminalOutput,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFD4D4D4),
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            if (rainbowMode) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "🌈 你已解锁彩虹模式！继续探索吧~",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(brush = rainbowBrush),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AlignRow(
    label: String,
    value: String,
    bottomPadding: androidx.compose.ui.unit.Dp = 4.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = bottomPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(50.dp),
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun createAboutComposeView(context: Context, onClick: Runnable): ComposeView {
    return ComposeView(context).apply {
        setContent {
            DrawerAboutContent(onClick = { onClick.run() })
        }
    }
}

fun createAboutComposeView(context: Context, onClick: () -> Unit): ComposeView {
    return ComposeView(context).apply {
        setContent {
            DrawerAboutContent(onClick = onClick)
        }
    }
}
