package com.example.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged

data class AegisAdminAreaNavItem(
    val areaId: String,
    val tableName: String,
    val label: String,
    val instanceCount: Int,
)

/**
 * Semantic color & shape tokens injected into [AegisSharedNavigationSidebar] so
 * both the Aegis Workbench theme (light/dark) and the standalone Studio dark theme
 * share one navigation implementation without duplicating layout code.
 */
data class AegisNavigationColors(
    val surface: Color,
    val surfaceSubtle: Color,
    val activeContainer: Color,
    val activeAccent: Color,
    val primaryText: Color,
    val mutedText: Color,
    val hairline: Color,
    val itemShape: Shape = RoundedCornerShape(6.dp),
    val monoFontFamily: FontFamily = FontFamily.Monospace,
)

/**
 * Shared domain-grouped navigation sidebar for the Aegis monorepo.
 *
 * Renders the 4 operational domains (Kernel, Storage, Workflows, SDLC) with collapsible
 * accordion sections, persists expanded domains and vertical scroll position across view
 * switches via [sidebarState], and guarantees 48dp minimum interactive touch targets.
 */
@Composable
fun AegisSharedNavigationSidebar(
    title: String,
    subtitle: String,
    modules: List<AegisNavModule>,
    activeModuleId: String,
    sidebarState: AegisSidebarState,
    colors: AegisNavigationColors,
    onSelectModule: (AegisNavModule) -> Unit,
    onToggleDomain: (AegisNavDomain) -> Unit,
    onScrollOffsetChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(initial = sidebarState.scrollOffsetPx),
    showCollapseButton: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    dynamicSubtitleFor: (AegisNavModule) -> String = { it.subtitle },
    adminAreas: List<AegisAdminAreaNavItem> = emptyList(),
    selectedAdminAreaId: String = "",
    onSelectAdminArea: (String) -> Unit = {},
    footerContent: (@Composable () -> Unit)? = null,
) {
    // Restore persisted scroll position when entering composition (e.g. drawer re-open / TV exit)
    LaunchedEffect(scrollState) {
        val target = sidebarState.scrollOffsetPx
        if (target > 0 && scrollState.value != target) {
            scrollState.scrollTo(target.coerceAtMost(scrollState.maxValue.coerceAtLeast(target)))
        }
    }

    // Persist scroll offset incrementally so view switches never reset sidebar scroll position
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }
            .distinctUntilChanged()
            .collect { offset -> onScrollOffsetChanged(offset) }
    }

    var filterQuery by rememberSaveable { mutableStateOf("") }
    val trimmedQuery = filterQuery.trim().lowercase()
    val filteredModules = if (trimmedQuery.isEmpty()) {
        modules
    } else {
        modules.filter {
            it.title.lowercase().contains(trimmedQuery) ||
                it.subtitle.lowercase().contains(trimmedQuery) ||
                it.id.lowercase().contains(trimmedQuery) ||
                it.domain.label.lowercase().contains(trimmedQuery)
        }
    }
    val filteredAdminAreas = if (trimmedQuery.isEmpty()) {
        adminAreas
    } else {
        adminAreas.filter {
            it.label.lowercase().contains(trimmedQuery) ||
                it.tableName.lowercase().contains(trimmedQuery) ||
                it.areaId.lowercase().contains(trimmedQuery)
        }
    }
    val activeDomain = modules.firstOrNull { it.id == activeModuleId }?.domain

    Column(
        modifier = modifier
            .background(colors.surface)
            .verticalScroll(scrollState)
            .padding(14.dp)
            .testTag("aegis_shared_sidebar"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Sidebar header + optional collapse toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    fontFamily = colors.monoFontFamily,
                    fontSize = 11.sp,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showCollapseButton) {
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("sidebar_collapse_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Collapse navigation sidebar",
                        tint = colors.mutedText,
                    )
                }
            }
        }

        // Aegis Filter Navigator search field
        OutlinedTextField(
            value = filterQuery,
            onValueChange = { filterQuery = it },
            singleLine = true,
            placeholder = {
                Text(
                    text = "Filter navigator & admin tables…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Filter navigator",
                    tint = colors.mutedText,
                    modifier = Modifier.size(16.dp),
                )
            },
            trailingIcon = {
                if (filterQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { filterQuery = "" },
                        modifier = Modifier.defaultMinSize(minWidth = 40.dp, minHeight = 40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear filter",
                            tint = colors.mutedText,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            },
            shape = colors.itemShape,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.primaryText),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.activeAccent,
                unfocusedBorderColor = colors.hairline,
                focusedContainerColor = colors.surfaceSubtle,
                unfocusedContainerColor = colors.surfaceSubtle,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("aegis_filter_navigator"),
        )

        // Independent Aegis Admin Areas (Table-backed sections)
        if (filteredAdminAreas.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ADMIN TABLES (AEGIS)",
                    fontFamily = colors.monoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.mutedText,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
                filteredAdminAreas.forEach { area ->
                    val selected = area.areaId == selectedAdminAreaId && activeModuleId == "admin_browser"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(colors.itemShape)
                            .background(if (selected) colors.activeContainer else colors.surfaceSubtle.copy(alpha = 0.5f))
                            .border(1.dp, if (selected) colors.activeAccent else colors.hairline, colors.itemShape)
                            .clickable { onSelectAdminArea(area.areaId) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("nav_admin_area_${area.areaId}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TableChart,
                            contentDescription = null,
                            tint = if (selected) colors.activeAccent else colors.mutedText,
                            modifier = Modifier.size(15.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = area.label,
                                fontFamily = colors.monoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) colors.activeAccent else colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = area.tableName,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = area.instanceCount.toString(),
                            fontFamily = colors.monoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) colors.activeAccent else colors.mutedText,
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.hairline)

        // 4 Domain Groups: Kernel, Storage, Workflows, SDLC
        AegisNavDomain.entries.forEachIndexed { domainIndex, domain ->
            val domainModules = filteredModules.filter { it.domain == domain }
            if (domainModules.isNotEmpty()) {
                val isExpanded = trimmedQuery.isNotEmpty() || (domain in sidebarState.expandedDomains)
                val containsActive = activeDomain == domain

                AegisNavigationDomainSection(
                    domain = domain,
                    modules = domainModules,
                    activeModuleId = activeModuleId,
                    isExpanded = isExpanded,
                    containsActive = containsActive,
                    colors = colors,
                    onToggle = { onToggleDomain(domain) },
                    onSelectModule = onSelectModule,
                    dynamicSubtitleFor = dynamicSubtitleFor,
                )

                if (domainIndex < AegisNavDomain.entries.lastIndex) {
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                }
            }
        }

        if (footerContent != null) {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(thickness = 1.dp, color = colors.hairline)
            footerContent()
        }
    }
}

@Composable
private fun AegisNavigationDomainSection(
    domain: AegisNavDomain,
    modules: List<AegisNavModule>,
    activeModuleId: String,
    isExpanded: Boolean,
    containsActive: Boolean,
    colors: AegisNavigationColors,
    onToggle: () -> Unit,
    onSelectModule: (AegisNavModule) -> Unit,
    dynamicSubtitleFor: (AegisNavModule) -> String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(colors.itemShape)
                .background(if (containsActive && !isExpanded) colors.activeContainer else Color.Transparent)
                .clickable(onClick = onToggle)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("nav_domain_toggle_${domain.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = domain.icon,
                contentDescription = null,
                tint = if (containsActive) colors.activeAccent else colors.mutedText,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = domain.label.uppercase(),
                fontFamily = colors.monoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (containsActive) colors.activeAccent else colors.mutedText,
                modifier = Modifier.weight(1f),
            )
            if (containsActive) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.activeAccent),
                )
            }
            Box(
                modifier = Modifier
                    .background(colors.surfaceSubtle, RoundedCornerShape(4.dp))
                    .border(1.dp, colors.hairline, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = modules.size.toString(),
                    fontFamily = colors.monoFontFamily,
                    fontSize = 10.sp,
                    color = if (containsActive) colors.activeAccent else colors.mutedText,
                )
            }
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (isExpanded) "Collapse ${domain.label}" else "Expand ${domain.label}",
                tint = colors.mutedText,
                modifier = Modifier.size(18.dp),
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                modules.forEach { module ->
                    AegisNavigationModuleRow(
                        module = module,
                        selected = module.id == activeModuleId,
                        subtitle = dynamicSubtitleFor(module),
                        colors = colors,
                        onClick = { onSelectModule(module) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AegisNavigationModuleRow(
    module: AegisNavModule,
    selected: Boolean,
    subtitle: String,
    colors: AegisNavigationColors,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(colors.itemShape)
            .background(if (selected) colors.activeContainer else colors.surface)
            .border(
                width = 1.dp,
                color = if (selected) colors.activeAccent else colors.hairline,
                shape = colors.itemShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(module.testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = module.icon,
            contentDescription = null,
            tint = if (selected) colors.activeAccent else colors.mutedText,
            modifier = Modifier.size(17.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = module.title,
                fontFamily = colors.monoFontFamily,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) colors.activeAccent else colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!module.badge.isNullOrBlank()) {
            Text(
                text = module.badge,
                fontFamily = colors.monoFontFamily,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) colors.activeAccent else colors.mutedText,
            )
        }
    }
}

/**
 * Compact 64.dp icon rail rendered on wide screens when the user collapses the sidebar.
 * Preserves instant 1-tap domain switching and a clear button to re-expand the full sidebar.
 */
@Composable
fun AegisCollapsedSidebarRail(
    activeDomain: AegisNavDomain,
    colors: AegisNavigationColors,
    onExpandSidebar: () -> Unit,
    onSelectDomain: (AegisNavDomain) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(colors.surface)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .testTag("aegis_collapsed_sidebar_rail"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = onExpandSidebar,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("sidebar_expand_toggle"),
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Expand navigation sidebar",
                tint = colors.activeAccent,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = colors.hairline)
        AegisNavDomain.entries.forEach { domain ->
            val selected = domain == activeDomain
            Column(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                    .clip(colors.itemShape)
                    .background(if (selected) colors.activeContainer else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.activeAccent else Color.Transparent,
                        shape = colors.itemShape,
                    )
                    .clickable { onSelectDomain(domain) }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("collapsed_rail_domain_${domain.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = domain.icon,
                    contentDescription = domain.label,
                    tint = if (selected) colors.activeAccent else colors.mutedText,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = domain.shortLabel,
                    fontFamily = colors.monoFontFamily,
                    fontSize = 9.sp,
                    color = if (selected) colors.activeAccent else colors.mutedText,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Shared 1-tap contextual module switcher bar displaying all sibling modules in the active domain.
 */
@Composable
fun AegisDomainSubBar(
    domain: AegisNavDomain,
    modules: List<AegisNavModule>,
    activeModuleId: String,
    colors: AegisNavigationColors,
    onSelectModule: (AegisNavModule) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = domain.label.uppercase(),
                fontFamily = colors.monoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = colors.mutedText,
                modifier = Modifier.padding(end = 4.dp),
            )
            modules.forEach { module ->
                val selected = module.id == activeModuleId
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(colors.itemShape)
                        .background(if (selected) colors.activeContainer else colors.surface)
                        .border(
                            width = 1.dp,
                            color = if (selected) colors.activeAccent else colors.hairline,
                            shape = colors.itemShape,
                        )
                        .clickable { onSelectModule(module) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("domain_subbar_${module.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = module.shortTitle,
                        fontFamily = colors.monoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) colors.activeAccent else colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.hairline)
    }
}
