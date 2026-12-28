package com.example.ui.platform

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.entity.DocumentType
import com.example.data.local.entity.ProjectStatus
import com.example.ui.components.AtharMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatArabicTimestamp
import com.example.ui.viewmodel.PlatformUiState
import com.example.ui.viewmodel.PlatformViewModel
import java.io.File

@Composable
fun DocumentsScreen(
    uiState: PlatformUiState,
    platformViewModel: PlatformViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val docs = uiState.operations.documents
    var search by remember { mutableStateOf("") }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingUri = uri
    }
    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingUri = uri
    }

    val filtered = docs.filter {
        val q = search.trim()
        q.isEmpty() || it.title.contains(q, true) || it.docType.contains(q, true) || it.notes.contains(q, true)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("documents_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("المستندات والفواتير", style = MaterialTheme.typography.titleLarge)
                Text("تخزين محلي خاص داخل الجهاز • ${docs.size} ملف", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { openDocLauncher.launch(arrayOf("application/pdf", "image/*", "text/*")) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استيراد ملف")
                    }
                    FilledTonalButton(
                        onClick = { pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("صورة فاتورة")
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("بحث في المستندات") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyPlatformCard(
                        icon = Icons.Outlined.Description,
                        title = "مركز المستندات فارغ",
                        subtitle = "احتفظ بالفواتير والضمانات والمخططات والعقود محليًا بدون الحاجة لأذونات تخزين شاملة."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { doc ->
                    val typeLabel = runCatching { DocumentType.valueOf(doc.docType).arabicLabel }.getOrDefault(doc.docType)
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("$typeLabel • ${doc.fileSizeBytes / 1024} KB • ${formatArabicTimestamp(doc.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                runCatching {
                                    val file = File(doc.filePath)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, doc.mimeType.ifBlank { "*/*" })
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(intent)
                                }
                            }) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = "فتح المستند")
                            }
                            IconButton(onClick = { platformViewModel.deleteDocument(doc) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف المستند")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingUri?.let { uri ->
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var docType by remember { mutableStateOf(DocumentType.INVOICE) }
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            title = { Text("حفظ المستند محليًا") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان المستند (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DocumentType.entries.forEach { t ->
                            FilterChip(selected = docType == t, onClick = { docType = t }, label = { Text(t.arabicLabel) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    platformViewModel.importAndSaveDocument(uri, title, docType, notes)
                    pendingUri = null
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { pendingUri = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
fun ProjectsScreen(
    uiState: PlatformUiState,
    platformViewModel: PlatformViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ops = uiState.operations
    var showCreateProject by remember { mutableStateOf(false) }
    var addTaskProjectId by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("projects_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("المشاريع والمهام", style = MaterialTheme.typography.titleLarge)
                Text("${ops.projects.size} مشروع • ${ops.tasks.size} مهمة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showCreateProject = true }, modifier = Modifier.testTag("projects_add_button")) {
                Icon(Icons.Outlined.Add, contentDescription = "مشروع جديد")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (ops.projects.isEmpty()) {
                item {
                    EmptyPlatformCard(
                        icon = Icons.Outlined.TaskAlt,
                        title = "لا توجد مشاريع نشطة",
                        subtitle = "نظّم مشاريع التجديد أو الجرد أو النقل بمهام واضحة ونسبة إنجاز حقيقية."
                    )
                }
            } else {
                items(ops.projects, key = { it.id }) { project ->
                    val projectTasks = ops.tasks.filter { it.projectId == project.id }
                    val completedCount = projectTasks.count { it.status == ProjectStatus.COMPLETED.name }
                    val progress = if (projectTasks.isEmpty()) 0f else completedCount.toFloat() / projectTasks.size.toFloat()
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(project.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("الإنجاز الفعلي: $completedCount/${projectTasks.size} مهمة (${(progress * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { platformViewModel.deleteProject(project.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف المشروع")
                                }
                            }
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            projectTasks.forEach { task ->
                                val done = task.status == ProjectStatus.COMPLETED.name
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = done,
                                        onCheckedChange = { platformViewModel.toggleTaskCompleted(task, it) }
                                    )
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            TextButton(onClick = { addTaskProjectId = project.id }) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إضافة مهمة")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateProject) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateProject = false },
            title = { Text("إنشاء مشروع جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المشروع") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("project_name_input"))
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("الوصف") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { platformViewModel.createProject(name, desc); showCreateProject = false }, enabled = name.isNotBlank(), modifier = Modifier.testTag("confirm_create_project")) { Text("إنشاء") }
            },
            dismissButton = { TextButton(onClick = { showCreateProject = false }) { Text("إلغاء") } }
        )
    }

    addTaskProjectId?.let { projId ->
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addTaskProjectId = null },
            title = { Text("إضافة مهمة للمشروع") },
            text = {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان المهمة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = { platformViewModel.addTask(projId, title); addTaskProjectId = null }, enabled = title.isNotBlank()) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { addTaskProjectId = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
fun ReportsScreen(
    uiState: PlatformUiState,
    platformViewModel: PlatformViewModel,
    onBack: () -> Unit,
    onAskAiReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val r = uiState.reportSummary
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("reports_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("التقارير والإحصائيات الفعلية", style = MaterialTheme.typography.titleLarge)
                Text("مستخرجة مباشرة من قاعدة البيانات المحلية", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = platformViewModel::refreshReportSummary) {
                Icon(Icons.Outlined.Refresh, contentDescription = "تحديث التقارير")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (r == null) {
                item { Text("جاري قراءة قاعدة البيانات...") }
            } else {
                item { SectionHeader(title = "المساحات والعقارات") }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtharMetricCard("العقارات", "${r.propertiesCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        AtharMetricCard("الغرف", "${r.roomsCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    }
                }
                item {
                    Text(
                        text = "غرف بدون أبعاد مكتملة: ${r.roomsMissingMeasurementsCount} • مباني: ${r.buildingsCount} • طوابق: ${r.floorsCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item { SectionHeader(title = "المخازن والمخزون") }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtharMetricCard("المخازن", "${r.warehousesCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        AtharMetricCard("الأصناف", "${r.inventoryItemsCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtharMetricCard("مخزون منخفض", "${r.lowStockCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        AtharMetricCard("إجمالي الحركات", "${r.stockTransactionsCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    }
                }

                item { SectionHeader(title = "الأصول والصيانة والمشاريع") }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtharMetricCard("الأصول الثابتة", "${r.assetsCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        AtharMetricCard("صيانة مفتوحة", "${r.openMaintenanceCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtharMetricCard("المشاريع", "${r.projectsCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                        AtharMetricCard("المهام المكتملة", "${r.completedTasksCount}/${r.totalTasksCount}", Icons.Outlined.Assessment, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                }
                item {
                    Text(
                        text = "تكلفة الصيانة المسجلة: ${r.totalMaintenanceCost.cleanQty()} • ضمانات تنتهي خلال 30 يومًا: ${r.warrantiesExpiringSoonCount} • مستندات محفوظة: ${r.documentsCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    Button(onClick = onAskAiReport, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Text("اطلب تحليل التقرير من مساعد أثَر الذكي")
                    }
                }
            }
        }
    }
}
