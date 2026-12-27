package com.termux.app

import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.*

data class CmdItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val cmd: String,
    val tags: List<String> = emptyList()
)

class DrawerSnippetCompose(private val mAct: TermuxActivity) {

    companion object {
        private const val FILE = "snippets.json"
        private const val MAX_NAME_LEN = 40
        private const val MAX_CMD_LEN = 2000
    }

    var isExpanded by mutableStateOf(false)
        private set

    private val items = mutableStateListOf<CmdItem>()
    private var editingItem by mutableStateOf<CmdItem?>(null)
    private var showEditor by mutableStateOf(false)
    private var searchQuery by mutableStateOf("")

    private var fileObserver: FileObserver? = null
    private var isSelfWriting = false

    // ★ 新增：懒加载标记
    private var isLoaded = false
    private val ioScope = CoroutineScope(Dispatchers.IO)
    private val mainScope = CoroutineScope(Dispatchers.Main)

    // ★ init 里只做轻量初始化，不读文件
    init {
        // 不再调用 load() 和 startFileObserver()
    }

    fun expand() { isExpanded = true }
    fun collapse() { isExpanded = false }
    fun onDestroy() { stopFileObserver() }

    // ★ 新增：供 DrawerPanel 首次显示时调用
    fun ensureLoaded() {
        if (isLoaded) return
        isLoaded = true
        load()
        startFileObserver()
    }

    // ★ 判断是否已加载（可选，供外部查询）
    fun isLoaded(): Boolean = isLoaded

    private fun snippetsDir(): File {
        val home = System.getenv("HOME") ?: File(mAct.filesDir, "home").absolutePath
        return File("$home/.termux")
    }

    private fun file(): File {
        val dir = snippetsDir()
        if (!dir.exists()) dir.mkdirs()
        return File(dir, FILE)
    }

    private fun startFileObserver() {
        val dir = snippetsDir()
        if (!dir.exists()) dir.mkdirs()
        fileObserver = object : FileObserver(dir.absolutePath, MODIFY or CLOSE_WRITE or DELETE or MOVED_TO) {
            override fun onEvent(event: Int, path: String?) {
                if (path == FILE && !isSelfWriting) {
                    Handler(Looper.getMainLooper()).post {
                        mAct.showToast("收藏夹已外部更新，自动刷新", false)
                        // 外部修改时重新后台加载
                        load()
                    }
                }
            }
        }
        fileObserver?.startWatching()
    }

    private fun stopFileObserver() {
        fileObserver?.stopWatching()
        fileObserver = null
    }

    // ★ 改造：后台线程读文件 + 解析，主线程更新状态
    private fun load() {
        if (!file().exists()) return
        ioScope.launch {
            try {
                val jsonText = withContext(Dispatchers.IO) { file().readText() }
                val arr = JSONArray(jsonText)
                val loaded = mutableListOf<CmdItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    loaded.add(
                        CmdItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", ""),
                            cmd = o.optString("cmd", ""),
                            tags = o.optJSONArray("tags")?.let { t ->
                                List(t.length()) { t.getString(it) }
                            } ?: emptyList()
                        )
                    )
                }
                // 切回主线程更新 UI 状态
                withContext(Dispatchers.Main) {
                    items.clear()
                    items.addAll(loaded)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    mAct.showToast("收藏夹加载失败: ${e.message}", true)
                }
            }
        }
    }

    private fun save() {
        try {
            isSelfWriting = true
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("cmd", item.cmd)
                        put("tags", JSONArray(item.tags))
                    }
                )
            }
            // ★ save 也放到后台写文件
            ioScope.launch {
                try {
                    file().writeText(arr.toString())
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        mAct.showToast("收藏夹保存失败: ${e.message}", true)
                    }
                } finally {
                    Handler(Looper.getMainLooper()).postDelayed({ isSelfWriting = false }, 800)
                }
            }
        } catch (e: Exception) {
            mAct.showToast("收藏夹保存失败: ${e.message}", true)
            isSelfWriting = false
        }
    }

    private fun addItem(name: String, cmd: String, tags: List<String>) {
        val trimmedName = name.trim().take(MAX_NAME_LEN)
        val trimmedCmd = cmd.trim().take(MAX_CMD_LEN)
        if (trimmedName.isEmpty() || trimmedCmd.isEmpty()) {
            mAct.showToast("名称和命令不能为空", false)
            return
        }
        items.add(CmdItem(name = trimmedName, cmd = trimmedCmd, tags = tags.map { it.trim() }))
        save()
        mAct.showToast("已添加", false)
    }

    private fun updateItem(item: CmdItem) {
        val idx = items.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            items[idx] = item.copy(
                name = item.name.take(MAX_NAME_LEN),
                cmd = item.cmd.take(MAX_CMD_LEN)
            )
            save()
            mAct.showToast("已更新", false)
        }
    }

    private fun deleteItem(item: CmdItem) {
        items.removeAll { it.id == item.id }
        save()
        mAct.showToast("已删除", false)
    }

    private fun actionInsert(item: CmdItem) {
        val cur = mAct.getCurrentSession() ?: run {
            mAct.showToast("会话未就绪，先敲几下回车～", false)
            return
        }
        if (!cur.isRunning) {
            mAct.showToast("会话未就绪，先敲几下回车～", false)
            return
        }
        cur.write(item.cmd)
        mAct.showToast("已插入", false)
    }

    private fun actionRun(item: CmdItem) {
        val cur = mAct.getCurrentSession() ?: run {
            mAct.showToast("会话未就绪，先敲几下回车～", false)
            return
        }
        if (!cur.isRunning) {
            mAct.showToast("会话未就绪，先敲几下回车～", false)
            return
        }
        cur.write("${item.cmd}\n")
        mAct.showToast("已运行", false)
    }

    // ==================== UI ====================

    @Composable
    fun Panel() {
        // ★ 用 derivedStateOf 减少无效 filter 计算
        val filteredItems by remember {
            derivedStateOf {
                if (searchQuery.isEmpty()) items
                else items.filter {
                    it.name.contains(searchQuery, true) ||
                    it.cmd.contains(searchQuery, true) ||
                    it.tags.any { tag -> tag.contains(searchQuery, true) }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("命令收藏夹", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = { showEditor = true }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Filled.Add, "添加", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(Modifier.height(4.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索命令...", fontSize = 12.sp) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Filled.Clear, null, modifier = Modifier.size(14.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                ),
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
            )

            Spacer(Modifier.height(4.dp))

            if (filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (searchQuery.isEmpty()) "暂无收藏命令，点 + 添加" else "没有匹配的命令",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        CompactSnippetRow(
                            item = item,
                            onInsert = { actionInsert(item) },
                            onRun = { actionRun(item) },
                            onEdit = { editingItem = item; showEditor = true },
                            onDelete = { deleteItem(item) }
                        )
                    }
                }
            }
        }

        if (showEditor) {
            EditorDialog(
                item = editingItem,
                onDismiss = { showEditor = false; editingItem = null },
                onSave = { name, cmd, tags ->
                    if (editingItem != null) updateItem(editingItem!!.copy(name = name, cmd = cmd, tags = tags))
                    else addItem(name, cmd, tags)
                    showEditor = false
                    editingItem = null
                }
            )
        }
    }

    @Composable
    private fun CompactSnippetRow(
        item: CmdItem,
        onInsert: () -> Unit,
        onRun: () -> Unit,
        onEdit: () -> Unit,
        onDelete: () -> Unit
    ) {
        var expanded by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (expanded) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                    RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 6.dp, vertical = if (expanded) 6.dp else 2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.name,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(4.dp))
                        item.tags.take(2).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(2.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(tag, modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp), fontSize = 9.sp)
                            }
                            Spacer(Modifier.width(2.dp))
                        }
                    }
                }
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(24.dp)) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        "展开",
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        item.cmd,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(6.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = onInsert, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.KeyboardArrowRight, null, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(1.dp))
                            Text("插入", fontSize = 10.sp)
                        }
                        Button(onClick = onRun, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(1.dp))
                            Text("运行", fontSize = 10.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Edit, null, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(1.dp))
                            Text("编辑", fontSize = 10.sp)
                        }
                        TextButton(
                            onClick = onDelete,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Filled.Delete, null, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(1.dp))
                            Text("删除", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun EditorDialog(
        item: CmdItem?,
        onDismiss: () -> Unit,
        onSave: (name: String, cmd: String, tags: List<String>) -> Unit
    ) {
        var name by remember { mutableStateOf(item?.name ?: "") }
        var cmd by remember { mutableStateOf(item?.cmd ?: "") }
        var tagsText by remember { mutableStateOf(item?.tags?.joinToString(", ") ?: "") }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (item == null) "添加命令" else "编辑命令", fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("名称") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cmd, onValueChange = { cmd = it }, label = { Text("命令") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tagsText, onValueChange = { tagsText = it }, label = { Text("标签（逗号分隔）") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(name, cmd, tags)
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
        )
    }
}
