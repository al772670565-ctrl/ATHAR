package com.example.feature.ai

import com.example.data.local.entity.AiSettingsEntity
import com.example.data.local.entity.MaintenancePriority
import com.example.data.local.entity.StockTransactionType
import com.example.data.local.entity.WarehouseMode
import com.example.data.repository.AtharRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.WarehouseRepository
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AiProposalAction(val arabicLabel: String) {
    CREATE_WAREHOUSE("إنشاء مخزن جديد"),
    ADD_INVENTORY_ITEM("إضافة صنف مخزني"),
    RECORD_STOCK_TX("تسجيل حركة مخزون"),
    CREATE_PROJECT("إنشاء مشروع"),
    ADD_PROJECT_TASK("إضافة مهمة لمشروع"),
    CREATE_MAINTENANCE("فتح طلب صيانة")
}

data class AIActionProposal(
    val action: AiProposalAction,
    val title: String,
    val currentValueSummary: String,
    val proposedValueSummary: String,
    val reason: String,
    val payloadJson: String
) {
    fun encode(): String = JSONObject().apply {
        put("action", action.name)
        put("title", title)
        put("currentValueSummary", currentValueSummary)
        put("proposedValueSummary", proposedValueSummary)
        put("reason", reason)
        put("payloadJson", payloadJson)
    }.toString()

    companion object {
        fun decode(raw: String): AIActionProposal? = runCatching {
            val o = JSONObject(raw)
            AIActionProposal(
                action = AiProposalAction.valueOf(o.getString("action")),
                title = o.getString("title"),
                currentValueSummary = o.optString("currentValueSummary", "غير موجود"),
                proposedValueSummary = o.optString("proposedValueSummary", ""),
                reason = o.optString("reason", ""),
                payloadJson = o.optString("payloadJson", "{}")
            )
        }.getOrNull()
    }
}

/**
 * Trusted read-only tools & explicitly-confirmed mutation executor.
 * NEVER executes raw SQL or table names supplied by an LLM.
 */
class AIToolExecutor(
    private val atharRepository: AtharRepository,
    private val warehouseRepository: WarehouseRepository,
    private val operationsRepository: OperationsRepository
) {
    suspend fun buildMinimalContext(
        scopeType: String?,
        scopeId: String?,
        userQuery: String,
        allowLocalDataContext: Boolean
    ): String {
        if (!allowLocalDataContext) return "المستخدم عطّل مشاركة البيانات المحلية في إعدادات الخصوصية."

        val q = userQuery.trim()
        val sb = StringBuilder()
        sb.appendLine("=== ملخص بيانات أثَر المحلية الفعلية (مصدر الأرقام: Room Database) ===")

        val report = operationsRepository.generateReportSummary()
        sb.appendLine(
            "الإحصائيات العامة: عقارات=${report.propertiesCount}, مباني=${report.buildingsCount}, " +
                "طوابق=${report.floorsCount}, غرف=${report.roomsCount} (بدون أبعاد مكتملة=${report.roomsMissingMeasurementsCount}), " +
                "مخازن=${report.warehousesCount}, أصناف مخزون=${report.inventoryItemsCount}, " +
                "منخفضة المخزون=${report.lowStockCount}, قريبة الانتهاء=${report.expiringSoonCount}, " +
                "أصول=${report.assetsCount}, صيانة مفتوحة=${report.openMaintenanceCount}, مشاريع=${report.projectsCount}, " +
                "مهام مكتملة=${report.completedTasksCount}/${report.totalTasksCount}."
        )

        val includeSpaces = scopeType == "ROOM" || scopeType == "HOME" || scopeType == null ||
            q.contains("غرف") || q.contains("منزل") || q.contains("مساح") || q.contains("بيت") || q.contains("room") || q.contains("أين")
        if (includeSpaces) {
            val properties = atharRepository.propertiesFlow.first().take(8)
            val rooms = atharRepository.roomsFlow.first().take(16)
            if (properties.isNotEmpty()) {
                sb.appendLine("العقارات: " + properties.joinToString(" | ") { "${it.name} (${it.type})" })
            }
            if (rooms.isNotEmpty()) {
                val filteredRooms = if (scopeType == "ROOM" && scopeId != null) {
                    rooms.filter { it.id == scopeId }
                } else rooms
                sb.appendLine("الغرف والمساحات:")
                filteredRooms.forEach { r ->
                    val dims = if (r.widthMeters != null && r.lengthMeters != null) {
                        "${r.widthMeters}م × ${r.lengthMeters}م × ${r.heightMeters ?: 2.8f}م"
                    } else "القياسات غير مكتملة"
                    sb.appendLine("- ${r.name}: $dims")
                }
            }
            val items = atharRepository.resolvedItemsFlow.first()
            val matchedItems = if (q.length >= 2) {
                items.filter { it.item.name.contains(q, true) || it.logicalPath.contains(q, true) }.take(8)
                    .ifEmpty { items.take(8) }
            } else items.take(8)
            if (matchedItems.isNotEmpty()) {
                sb.appendLine("الأغراض المسجلة في الأماكن:")
                matchedItems.forEach { ri ->
                    sb.appendLine("- ${ri.item.name} (الكمية: ${ri.item.quantity}) — المسار: ${ri.logicalPath}")
                }
            }
        }

        val includeWarehouses = scopeType == "WAREHOUSE" || scopeType == null ||
            q.contains("مخز") || q.contains("مستودع") || q.contains("صنف") || q.contains("مخزون") || q.contains("stock") || q.contains("جرد") || q.contains("أين") || q.contains("كم")
        if (includeWarehouses) {
            val whs = warehouseRepository.warehousesFlow.first().take(10)
            if (whs.isNotEmpty()) {
                sb.appendLine("المخازن والمستودعات: " + whs.joinToString(" | ") { "${it.name} (${it.mode})" })
            }
            val stock = warehouseRepository.resolvedStockFlow.first()
            val filteredStock = if (scopeType == "WAREHOUSE" && scopeId != null) {
                stock.filter { it.warehouse.id == scopeId }
            } else if (q.length >= 2) {
                stock.filter { it.item.name.contains(q, true) || it.item.sku.contains(q, true) }.take(15)
                    .ifEmpty { stock.take(12) }
            } else stock.take(12)
            if (filteredStock.isNotEmpty()) {
                sb.appendLine("الأرصدة الفعلية:")
                filteredStock.forEach { s ->
                    val lowFlag = if (s.isLowStock) " [منخفض]" else ""
                    sb.appendLine("- ${s.item.name}: ${s.balance.onHandQty} ${s.item.unit} (متاح: ${s.balance.availableQty})$lowFlag — الموقع: ${s.locationPath}")
                }
            }
            val lowStock = warehouseRepository.getLowStockEntriesOnce()
            if (lowStock.isNotEmpty()) {
                sb.appendLine("تنبيهات نقص المخزون: " + lowStock.take(8).joinToString("، ") { "${it.item.name} (${it.balance.availableQty}/${it.item.minStock})" })
            }
        }

        val includeOps = scopeType == "MAINTENANCE" || scopeType == "PROJECT" || scopeType == null ||
            q.contains("أصل") || q.contains("صيان") || q.contains("عطل") || q.contains("مشروع") || q.contains("مهم") || q.contains("مستند")
        if (includeOps) {
            val assets = operationsRepository.assetsFlow.first().take(10)
            if (assets.isNotEmpty()) {
                sb.appendLine("الأصول الثابتة: " + assets.joinToString(" | ") { "${it.name} (${it.status}, ${it.locationLabel})" })
            }
            val openMnt = operationsRepository.maintenanceRecordsFlow.first().filter { it.status != "COMPLETED" }.take(8)
            if (openMnt.isNotEmpty()) {
                sb.appendLine("طلبات الصيانة المفتوحة: " + openMnt.joinToString(" | ") { "${it.title} (${it.priority})" })
            }
            val projects = operationsRepository.projectsFlow.first().take(6)
            if (projects.isNotEmpty()) {
                sb.appendLine("المشاريع: " + projects.joinToString(" | ") { "${it.name} (${it.status})" })
            }
        }

        return sb.toString().take(4500)
    }

    /**
     * Executes an action ONLY after explicit user confirmation in the UI.
     */
    suspend fun executeConfirmedProposal(proposal: AIActionProposal): String {
        val json = JSONObject(proposal.payloadJson)
        return when (proposal.action) {
            AiProposalAction.CREATE_WAREHOUSE -> {
                val name = json.getString("name")
                val modeStr = json.optString("mode", WarehouseMode.PERSONAL.name)
                val mode = runCatching { WarehouseMode.valueOf(modeStr) }.getOrDefault(WarehouseMode.PERSONAL)
                val created = warehouseRepository.createWarehouse(name, mode, actor = "AI_CONFIRMED")
                "تم إنشاء المخزن «${created.name}» بنجاح."
            }
            AiProposalAction.ADD_INVENTORY_ITEM -> {
                val name = json.getString("name")
                val warehouseId = json.optString("warehouseId").ifBlank {
                    warehouseRepository.warehousesFlow.first().firstOrNull()?.id
                        ?: throw IllegalArgumentException("لا يوجد مخزن متاح. أنشئ مخزنًا أولًا.")
                }
                val qty = json.optDouble("initialQty", 0.0)
                val unit = json.optString("unit", "قطعة")
                val created = warehouseRepository.createInventoryItemWithInitialStock(
                    name = name,
                    warehouseId = warehouseId,
                    initialQty = qty,
                    unit = unit,
                    actor = "AI_CONFIRMED"
                )
                "تمت إضافة الصنف «${created.name}» بكمية $qty $unit."
            }
            AiProposalAction.RECORD_STOCK_TX -> {
                val itemId = json.getString("itemId")
                val warehouseId = json.getString("warehouseId")
                val txType = StockTransactionType.valueOf(json.getString("txType"))
                val qty = json.getDouble("quantity")
                val reason = json.optString("reason", "عملية مؤكدة من مساعد أثَر")
                warehouseRepository.recordStockTransaction(
                    itemId = itemId,
                    warehouseId = warehouseId,
                    txType = txType,
                    quantity = qty,
                    reason = reason,
                    actor = "AI_CONFIRMED"
                )
                "تم تسجيل حركة ${txType.arabicLabel} بكمية $qty وتحديث الرصيد."
            }
            AiProposalAction.CREATE_PROJECT -> {
                val name = json.getString("name")
                val desc = json.optString("description", "")
                val created = operationsRepository.createProject(name, desc, actor = "AI_CONFIRMED")
                "تم إنشاء المشروع «${created.name}» بنجاح."
            }
            AiProposalAction.ADD_PROJECT_TASK -> {
                val projectId = json.optString("projectId").ifBlank {
                    operationsRepository.projectsFlow.first().firstOrNull()?.id
                        ?: throw IllegalArgumentException("لا يوجد مشروع متاح لإضافة المهمة إليه.")
                }
                val title = json.getString("title")
                val priority = runCatching {
                    MaintenancePriority.valueOf(json.optString("priority", MaintenancePriority.MEDIUM.name))
                }.getOrDefault(MaintenancePriority.MEDIUM)
                operationsRepository.addTask(projectId, title, priority = priority, actor = "AI_CONFIRMED")
                "تمت إضافة المهمة «$title» بنجاح."
            }
            AiProposalAction.CREATE_MAINTENANCE -> {
                val title = json.getString("title")
                val desc = json.optString("description", "")
                val priority = runCatching {
                    MaintenancePriority.valueOf(json.optString("priority", MaintenancePriority.MEDIUM.name))
                }.getOrDefault(MaintenancePriority.MEDIUM)
                operationsRepository.createMaintenanceRecord(
                    title = title,
                    description = desc,
                    priority = priority,
                    actor = "AI_CONFIRMED"
                )
                "تم فتح طلب الصيانة «$title» بنجاح."
            }
        }
    }

    /**
     * Extracts an optional structured proposal block if the assistant emitted one cleanly,
     * keeping proposal execution strictly behind explicit user confirmation.
     */
    fun extractProposalIfPresent(assistantText: String): AIActionProposal? {
        val startTag = "<ATHAR_PROPOSAL>"
        val endTag = "</ATHAR_PROPOSAL>"
        val start = assistantText.indexOf(startTag)
        val end = assistantText.indexOf(endTag)
        if (start == -1 || end == -1 || end <= start) return null
        val jsonText = assistantText.substring(start + startTag.length, end).trim()
        return AIActionProposal.decode(jsonText)
    }

    fun stripProposalTag(assistantText: String): String {
        val startTag = "<ATHAR_PROPOSAL>"
        val endTag = "</ATHAR_PROPOSAL>"
        val start = assistantText.indexOf(startTag)
        val end = assistantText.indexOf(endTag)
        if (start == -1 || end == -1 || end <= start) return assistantText
        return (assistantText.substring(0, start) + assistantText.substring(end + endTag.length)).trim()
    }
}

class AIUsageManager(private val database: com.example.data.local.AtharDatabase) {
    private val aiDao = database.aiDao()

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    suspend fun getOrInitSettings(): AiSettingsEntity {
        val today = todayKey()
        val existing = aiDao.getSettingsOnce() ?: AiSettingsEntity(lastQuotaDay = today)
        return if (existing.lastQuotaDay != today) {
            val reset = existing.copy(dailyUsedCount = 0, lastQuotaDay = today, updatedAt = System.currentTimeMillis())
            aiDao.upsertSettings(reset)
            reset
        } else {
            existing
        }
    }

    suspend fun checkCanSend(): Pair<Boolean, AiFailureException?> {
        val settings = getOrInitSettings()
        if (!settings.aiEnabled) {
            return false to AiFailureException(
                AiErrorType.DisabledByUser,
                "تم تعطيل الذكاء الاصطناعي من الإعدادات. يمكنك إعادة تفعيله متى شئت."
            )
        }
        if (settings.dailyUsedCount >= settings.dailyQuotaLimit) {
            return false to AiFailureException(
                AiErrorType.QuotaExhausted,
                "تم الوصول إلى الحد اليومي للحصة المجانية المشتركة (${settings.dailyQuotaLimit} طلبًا). لن يتم خصم أي رسوم، وتعود الحصة تلقائيًا غدًا."
            )
        }
        return true to null
    }

    suspend fun recordRequestUsed() {
        val current = getOrInitSettings()
        aiDao.upsertSettings(
            current.copy(
                dailyUsedCount = current.dailyUsedCount + 1,
                updatedAt = System.currentTimeMillis()
            )
        )
    }
}
