package org.rufox.next.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSectionLabel
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.RufoxTopTitle
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.model.BarLayout
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.ImportPreviewStats
import org.rufox.next.core.model.MinistryCertConfig
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.ThemeMode

enum class SettingsDestination {
    HUB,
    APPEARANCE,
    MINISTRY,
    CONTAINERS,
    PRIVACY,
    BACKUP,
    BOOKMARKS,
    HISTORY
}

@Composable
fun SettingsHubScreen(
    settings: BrowserSettings,
    containerCount: Int,
    onNavigate: (SettingsDestination) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val minActive = MinistryCertPolicy.isEnabled(settings.ministryCert)
    val minSummary = MinistryCertPolicy.summary(settings.ministryCert)

    fun matches(title: String, sub: String): Boolean {
        val q = query.trim().lowercase()
        return q.isEmpty() || title.lowercase().contains(q) || sub.lowercase().contains(q)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "Настройки", subtitle = "Rufox 2.0 · Standalone GeckoView")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                RufoxSectionLabel("Интерфейс и изоляция")
                RufoxSegmentedGroup {
                    val itemsList = buildList<Triple<SettingsDestination, String, String>> {
                        if (matches("Внешний вид", "Панель (3 режима), Тёмная, AMOLED, Светлая")) {
                            add(Triple(SettingsDestination.APPEARANCE, "Внешний вид", "Панель (3 режима), Тёмная, AMOLED, Светлая"))
                        }
                        if (matches("Контейнеры", "$containerCount профилей · строгая изоляция contextId")) {
                            add(Triple(SettingsDestination.CONTAINERS, "Контейнеры", "$containerCount профилей · строгая изоляция contextId"))
                        }
                        if (matches("Сертификаты Минцифры", minSummary)) {
                            add(Triple(SettingsDestination.MINISTRY, "Сертификаты Минцифры", minSummary))
                        }
                        if (matches("Импорт и экспорт данных", "AES-256-GCM и предпросмотр статистики")) {
                            add(Triple(SettingsDestination.BACKUP, "Импорт и экспорт данных", "AES-256-GCM и предпросмотр статистики"))
                        }
                        if (matches("Конфиденциальность", "HTTPS-Only, строгий ETP, без телеметрии")) {
                            add(Triple(SettingsDestination.PRIVACY, "Конфиденциальность", "HTTPS-Only, строгий ETP, без телеметрии"))
                        }
                    }
                    itemsList.forEachIndexed { idx, (dest, title, sub) ->
                        val icon = when (dest) {
                            SettingsDestination.APPEARANCE -> Icons.Rounded.Palette
                            SettingsDestination.CONTAINERS -> Icons.Rounded.GridView
                            SettingsDestination.MINISTRY -> Icons.Rounded.Shield
                            SettingsDestination.BACKUP -> Icons.Rounded.Key
                            else -> Icons.Rounded.Lock
                        }
                        RufoxSegmentedRow(
                            title = title,
                            subtitle = sub,
                            shape = RufoxShapes.segmented(idx, itemsList.size),
                            icon = icon,
                            showChevron = dest != SettingsDestination.MINISTRY,
                            trailing = if (dest == SettingsDestination.MINISTRY) {
                                {
                                    RufoxStatusPill(
                                        text = if (minActive) "Активно" else "Выкл",
                                        tone = if (minActive) StatusTone.OK else StatusTone.WARN
                                    )
                                }
                            } else {
                                null
                            },
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { onNavigate(dest) }
                        )
                    }
                }
            }
        }
        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled) {
            BottomSearchField(
                value = query,
                placeholder = "Поиск по настройкам...",
                onValueChange = { query = it },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun AppearanceScreen(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "Внешний вид", subtitle = "Панель, тема и отклик 120 Гц")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                RufoxSectionLabel("Раскладка панели браузера")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        BarLayout.DUAL_BOTTOM to "2-строчный",
                        BarLayout.FLOATING_M3E to "M3E Floating",
                        BarLayout.EDGE_SPLIT to "Edge Split"
                    ).forEach { (layout, label) ->
                        val active = settings.barLayout == layout
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(
                                    width = 1.5.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { onUpdateSettings { it.copy(barLayout = layout) } }
                                .padding(vertical = 14.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                RufoxSectionLabel("Тема оформления")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        ThemeMode.DARK to "Тёмная",
                        ThemeMode.AMOLED to "AMOLED",
                        ThemeMode.LIGHT to "Светлая"
                    ).forEach { (mode, label) ->
                        val active = settings.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { onUpdateSettings { it.copy(themeMode = mode) } }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                RufoxSectionLabel("Движение и отклик")
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Тактильная отдача",
                        subtitle = "Отклики при нажатиях, меню и переключениях",
                        checked = settings.hapticsEnabled,
                        shape = RufoxShapes.segmented(0, 2),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { flag -> onUpdateSettings { it.copy(hapticsEnabled = flag) } }
                    )
                    RufoxSwitchRow(
                        title = "Сворачивать панель при прокрутке",
                        subtitle = "Убирает панель при чтении длинных страниц",
                        checked = settings.collapseToolbarOnScroll,
                        shape = RufoxShapes.segmented(1, 2),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { flag -> onUpdateSettings { it.copy(collapseToolbarOnScroll = flag) } }
                    )
                }
            }
        }
        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }
}

@Composable
fun MinistryCertScreen(
    config: MinistryCertConfig,
    hapticsEnabled: Boolean,
    onUpdateConfig: (MinistryCertConfig) -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var showCertInfo by remember { mutableStateOf(false) }
    var showAddDomain by remember { mutableStateOf(false) }
    var overlapDomain by remember { mutableStateOf<String?>(null) }

    val active = MinistryCertPolicy.isEnabled(config)
    val summary = MinistryCertPolicy.summary(config)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(
            title = "Сертификаты Минцифры",
            subtitle = "Закреплённая 3-звенная цепочка · без IP"
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.Card)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RufoxShapes.Card)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Сайт → Sub CA (2022/2024) → Root CA · DER SHA-256",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    RufoxStatusPill(
                        text = if (active) "Активно" else "Выкл",
                        tone = if (active) StatusTone.OK else StatusTone.WARN
                    )
                }
            }

            item {
                RufoxSectionLabel("Встроенные доменные зоны")
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Зона .ru",
                        subtitle = if (config.zoneRuEnabled) "Доверие включено для доменов .ru" else "Зона отключена",
                        checked = config.zoneRuEnabled,
                        shape = RufoxShapes.segmented(0, 3),
                        icon = Icons.Rounded.Shield,
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(zoneRuEnabled = it)) }
                    )
                    RufoxSwitchRow(
                        title = "Зона .рф",
                        subtitle = if (config.zoneRfEnabled) "Доверие включено для доменов .рф" else "Зона отключена",
                        checked = config.zoneRfEnabled,
                        shape = RufoxShapes.segmented(1, 3),
                        icon = Icons.Rounded.Shield,
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(zoneRfEnabled = it)) }
                    )
                    RufoxSwitchRow(
                        title = "Зона .su",
                        subtitle = if (config.zoneSuEnabled) "Доверие включено для доменов .su" else "Зона отключена",
                        checked = config.zoneSuEnabled,
                        shape = RufoxShapes.segmented(2, 3),
                        icon = Icons.Rounded.Shield,
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(zoneSuEnabled = it)) }
                    )
                }
            }

            item {
                RufoxSectionLabel("Отдельные домены (${config.customDomains.size}/${MinistryCertPolicy.MAX_CUSTOM_DOMAINS})")
                RufoxSegmentedGroup {
                    if (config.customDomains.isEmpty()) {
                        RufoxSegmentedRow(
                            title = "Список доменов пуст",
                            subtitle = "Нажмите «+ Домен» для добавления до 100 доменов",
                            shape = RufoxShapes.Card
                        )
                    } else {
                        config.customDomains.forEachIndexed { idx, domain ->
                            val covers = MinistryCertPolicy.coveringRules(domain, config)
                            val hasOverlap = covers.isNotEmpty()
                            RufoxSegmentedRow(
                                title = domain,
                                subtitle = if (hasOverlap) "Покрыто: ${covers.joinToString(", ")}" else "Домен и поддомены · отдельное правило",
                                shape = RufoxShapes.segmented(idx, config.customDomains.size),
                                trailing = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (hasOverlap) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(ext.warnSoft)
                                                    .clickable { overlapDomain = domain },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PriorityHigh,
                                                    contentDescription = "Пересечение",
                                                    tint = ext.warn,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(ext.dangerSoft)
                                                .clickable {
                                                    onUpdateConfig(config.copy(customDomains = config.customDomains.filterNot { it == domain }))
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Удалить",
                                                tint = ext.danger,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled) {
            Spacer(Modifier.weight(1f))
            RufoxPillButton(text = "Сведения", primary = false, hapticsEnabled = hapticsEnabled) {
                showCertInfo = true
            }
            RufoxPillButton(text = "+ Домен", primary = true, hapticsEnabled = hapticsEnabled) {
                showAddDomain = true
            }
        }
    }

    if (showCertInfo) {
        AlertDialog(
            onDismissRequest = { showCertInfo = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Сведения о сертификатах", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Закреплённая 3-звенная цепочка: сайт → Sub CA → Root CA. Прямая подпись корнем, неизвестные промежуточные УЦ и IP-соединения запрещены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("${MinistryCertPolicy.ROOT_CA_NAME}\nДо: ${MinistryCertPolicy.ROOT_CA_EXPIRY}\nSHA-256: ${MinistryCertPolicy.ROOT_CA_SHA256}", style = MaterialTheme.typography.bodySmall)
                    Text("${MinistryCertPolicy.SUB_CA_2024_NAME}\nДо: ${MinistryCertPolicy.SUB_CA_2024_EXPIRY}", style = MaterialTheme.typography.bodySmall)
                    Text("${MinistryCertPolicy.SUB_CA_2022_NAME}\nДо: ${MinistryCertPolicy.SUB_CA_2022_EXPIRY}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { RufoxPillButton(text = "Понятно") { showCertInfo = false } }
        )
    }

    overlapDomain?.let { dom ->
        val covers = MinistryCertPolicy.coveringRules(dom, config)
        AlertDialog(
            onDismissRequest = { overlapDomain = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Пересечение правил доверия", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Домен $dom уже покрыт правилом: ${covers.joinToString(", ")}. Запись сохранена как резервная и начнёт действовать самостоятельно, если отключить зону.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = { RufoxPillButton(text = "Закрыть") { overlapDomain = null } }
        )
    }

    if (showAddDomain) {
        var input by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddDomain = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Добавить отдельный домен", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            error = null
                        },
                        label = { Text("например tochka.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(text = error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ext.warn)
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showAddDomain = false } },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    when (val result = MinistryCertPolicy.validateNewDomain(input, config)) {
                        is MinistryCertPolicy.DomainValidation.Invalid -> error = result.reason
                        is MinistryCertPolicy.DomainValidation.Valid -> {
                            onUpdateConfig(config.copy(customDomains = listOf(result.normalized) + config.customDomains))
                            showAddDomain = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun ContainersScreen(
    containers: List<RufoxContainer>,
    tabCountByContainer: Map<String, Int>,
    hapticsEnabled: Boolean,
    onAddContainer: (String) -> Unit,
    onSelectContainerMode: (RufoxContainer) -> Unit,
    onBack: () -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "Контейнеры", subtitle = "Строгая изоляция cookie, вкладок и свайпов")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            item {
                RufoxSegmentedGroup {
                    containers.forEachIndexed { idx, container ->
                        val count = tabCountByContainer[container.id] ?: 0
                        val color = Color(container.colorArgb)
                        RufoxSegmentedRow(
                            title = container.name,
                            subtitle = "$count вкладок · contextId: ${container.id.takeLast(8)}",
                            shape = RufoxShapes.segmented(idx, containers.size),
                            icon = Icons.Rounded.GridView,
                            iconTint = color,
                            iconBackground = color.copy(alpha = 0.16f),
                            showChevron = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onSelectContainerMode(container) }
                        )
                    }
                }
            }
        }
        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled) {
            Spacer(Modifier.weight(1f))
            RufoxPillButton(text = "+ Контейнер", hapticsEnabled = hapticsEnabled) { showCreate = true }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Новый контейнер", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название профиля") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showCreate = false } },
            confirmButton = {
                RufoxPillButton(text = "Создать") {
                    if (name.isNotBlank()) {
                        onAddContainer(name.trim())
                        showCreate = false
                    }
                }
            }
        )
    }
}

@Composable
fun PrivacyScreen(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "Конфиденциальность", subtitle = "Полный разрыв с Mozilla Sync и телеметрией")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Только HTTPS (HTTPS-Only)",
                        subtitle = "Принудительно шифровать соединения во всех вкладках",
                        checked = settings.httpsOnly,
                        shape = RufoxShapes.segmented(0, 4),
                        icon = Icons.Rounded.Lock,
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { flag -> onUpdateSettings { it.copy(httpsOnly = flag) } }
                    )
                    RufoxSwitchRow(
                        title = "Строгая защита от трекеров (ETP)",
                        subtitle = "Блокировка скриптов слежения и чистка UTM-параметров",
                        checked = settings.strictTrackingProtection,
                        shape = RufoxShapes.segmented(1, 4),
                        icon = Icons.Rounded.Shield,
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { flag -> onUpdateSettings { it.copy(strictTrackingProtection = flag) } }
                    )
                    RufoxSwitchRow(
                        title = "Спрашивать режим внешних ссылок",
                        subtitle = "Выбор: Обычная / Инкогнито / Контейнер",
                        checked = settings.askExternalLinkMode,
                        shape = RufoxShapes.segmented(2, 4),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { flag -> onUpdateSettings { it.copy(askExternalLinkMode = flag) } }
                    )
                    RufoxSwitchRow(
                        title = "Блокировать скриншоты в Инкогнито",
                        subtitle = "Скрывать содержимое приватных вкладок в недавних",
                        checked = settings.blockIncognitoScreenshots,
                        shape = RufoxShapes.segmented(3, 4),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { flag -> onUpdateSettings { it.copy(blockIncognitoScreenshots = flag) } }
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.Card)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RufoxShapes.Card)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Телеметрия и Sync отсутствуют", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text("Без Glean, Nimbus, Adjust, Sentry и FxA", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RufoxStatusPill(text = "0 SDK", tone = StatusTone.OK)
                }
            }
        }
        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }
}

@Composable
fun BackupScreen(
    hapticsEnabled: Boolean,
    previewStats: ImportPreviewStats?,
    statusMessage: String?,
    onRequestExport: (password: String?) -> Unit,
    onRequestPickImport: () -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImportPreview: () -> Unit,
    onBack: () -> Unit
) {
    var encryptWithPassword by remember { mutableStateOf(true) }
    var exportPassword by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "Импорт и экспорт", subtitle = "AES-256-GCM и предпросмотр статистики")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Шифровать паролем (AES-256-GCM)",
                        subtitle = "PBKDF2-SHA256 · опционально без cookie",
                        checked = encryptWithPassword,
                        shape = RufoxShapes.Card,
                        icon = Icons.Rounded.Key,
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { encryptWithPassword = it }
                    )
                }
            }
            if (encryptWithPassword) {
                item {
                    OutlinedTextField(
                        value = exportPassword,
                        onValueChange = { exportPassword = it },
                        label = { Text("Пароль шифрования") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                item {
                    RufoxStatusPill(text = statusMessage, tone = StatusTone.PRIMARY)
                }
            }
            if (previewStats != null) {
                item {
                    RufoxSectionLabel("Предпросмотр импорта")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RufoxShapes.Card)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Новых закладок: ${previewStats.newBookmarks} · Папок: ${previewStats.newFolders} · Ярлыков: ${previewStats.newShortcuts}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Повторов пропущено: ${previewStats.duplicatesSkipped}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RufoxPillButton(text = "Отмена", primary = false, hapticsEnabled = hapticsEnabled, onClick = onCancelImportPreview)
                            RufoxPillButton(text = "Подтвердить импорт", hapticsEnabled = hapticsEnabled, onClick = onConfirmImport)
                        }
                    }
                }
            }
        }
        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled) {
            Spacer(Modifier.weight(1f))
            RufoxPillButton(text = "Импорт", primary = false, hapticsEnabled = hapticsEnabled, onClick = onRequestPickImport)
            RufoxPillButton(text = "Экспорт", primary = true, hapticsEnabled = hapticsEnabled) {
                onRequestExport(if (encryptWithPassword) exportPassword.ifBlank { null } else null)
            }
        }
    }
}

@Composable
fun BookmarksScreen(
    bookmarks: List<RufoxBookmark>,
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(bookmarks, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) bookmarks else bookmarks.filter {
            it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "Закладки", subtitle = "${bookmarks.size} сохранённых ссылок")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    RufoxSegmentedRow(title = "Закладок пока нет", subtitle = "Добавляйте сайты через главное меню")
                }
            } else {
                itemsIndexed(filtered, key = { _, bm -> bm.id }) { idx, bm ->
                    RufoxSegmentedRow(
                        title = bm.title,
                        subtitle = bm.url,
                        shape = RufoxShapes.segmented(idx, filtered.size),
                        icon = Icons.Rounded.Bookmark,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onOpenUrl(bm.url) },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Удалить",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { onDeleteBookmark(bm.id) }
                            )
                        }
                    )
                }
            }
        }
        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled) {
            BottomSearchField(
                value = query,
                placeholder = "Поиск закладок...",
                onValueChange = { query = it },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<RufoxHistoryItem>,
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(history, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) history else history.filter {
            it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "История", subtitle = "Только локальное хранение")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    RufoxSegmentedRow(title = "История пуста", subtitle = "Посещённые сайты появятся здесь")
                }
            } else {
                itemsIndexed(filtered, key = { idx, item -> "${item.url}_${item.visitedAt}_$idx" }) { idx, item ->
                    RufoxSegmentedRow(
                        title = item.title,
                        subtitle = item.url,
                        shape = RufoxShapes.segmented(idx, filtered.size),
                        icon = Icons.Rounded.History,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onOpenUrl(item.url) }
                    )
                }
            }
        }
        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled) {
            BottomSearchField(
                value = query,
                placeholder = "Поиск по истории...",
                onValueChange = { query = it },
                modifier = Modifier.weight(1f)
            )
            RufoxPillButton(
                text = "Очистить",
                primary = false,
                danger = true,
                hapticsEnabled = hapticsEnabled,
                onClick = onClearHistory
            )
        }
    }
}

@Composable
private fun BottomSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
