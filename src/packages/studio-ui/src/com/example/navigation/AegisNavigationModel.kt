package com.example.navigation

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The 4 canonical operational domains grouping all 16 primary modules of the Aegis monorepo.
 */
enum class AegisNavDomain(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val icon: ImageVector,
) {
    KERNEL(
        id = "kernel",
        label = "Kernel",
        shortLabel = "Kernel",
        description = "Genesis Workshop, Route Map, Piumarta Control Plane & OS Host",
        icon = Icons.Rounded.Memory,
    ),
    STORAGE(
        id = "storage",
        label = "Storage",
        shortLabel = "Storage",
        description = "S3 + IPFS CAS Vault, Tor Onion v3 Mesh, Doc Store & Ripple Audit",
        icon = Icons.Rounded.Storage,
    ),
    WORKFLOWS(
        id = "workflows",
        label = "Workflows",
        shortLabel = "Workflows",
        description = "Command Overview, AI Copilot, Workflow Studio & Plugin Ecosystem",
        icon = Icons.Rounded.AccountTree,
    ),
    SDLC(
        id = "sdlc",
        label = "SDLC",
        shortLabel = "SDLC",
        description = "Delivery & Specs, Quality & Security, Standards & ADR Registry",
        icon = Icons.Rounded.VerifiedUser,
    ),
}

/**
 * Target destination within the unified Aegis Workbench + Studio architecture.
 */
sealed interface AegisNavDestination {
    data class Workbench(val primaryViewId: String) : AegisNavDestination
    data class Studio(val routeId: String, val subTabIndex: Int? = null) : AegisNavDestination
}

/**
 * Descriptor for one of the 16 primary Aegis modules rendered by the shared navigation sidebar.
 */
data class AegisNavModule(
    val id: String,
    val index: Int,
    val domain: AegisNavDomain,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String,
    val badge: String? = null,
    val destination: AegisNavDestination,
)

/**
 * Persisted sidebar state shared across view switches, layout transitions, and restarts.
 */
data class AegisSidebarState(
    val isCollapsed: Boolean = false,
    val expandedDomains: Set<AegisNavDomain> = AegisNavDomain.entries.toSet(),
    val scrollOffsetPx: Int = 0,
)

/**
 * Lightweight synchronous SharedPreferences store backing [AegisSidebarState] so
 * collapsed/expanded rail state, open domain accordions, and scroll offset survive
 * view switches, drawer re-opens, orientation changes, and process restarts.
 */
class AegisSidebarStateStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AegisSidebarState {
        val isCollapsed = prefs.getBoolean(KEY_COLLAPSED, false)
        val scrollOffset = prefs.getInt(KEY_SCROLL_OFFSET, 0).coerceAtLeast(0)
        val rawExpanded = prefs.getStringSet(KEY_EXPANDED_DOMAINS, null)
        val expanded = if (rawExpanded == null) {
            AegisNavDomain.entries.toSet()
        } else {
            rawExpanded.mapNotNull { id -> AegisNavDomain.entries.firstOrNull { it.id == id } }.toSet()
        }
        return AegisSidebarState(
            isCollapsed = isCollapsed,
            expandedDomains = expanded,
            scrollOffsetPx = scrollOffset,
        )
    }

    fun save(state: AegisSidebarState) {
        prefs.edit()
            .putBoolean(KEY_COLLAPSED, state.isCollapsed)
            .putStringSet(KEY_EXPANDED_DOMAINS, state.expandedDomains.map { it.id }.toSet())
            .putInt(KEY_SCROLL_OFFSET, state.scrollOffsetPx.coerceAtLeast(0))
            .apply()
    }

    fun saveCollapsed(collapsed: Boolean) {
        prefs.edit().putBoolean(KEY_COLLAPSED, collapsed).apply()
    }

    fun saveExpandedDomains(domains: Set<AegisNavDomain>) {
        prefs.edit().putStringSet(KEY_EXPANDED_DOMAINS, domains.map { it.id }.toSet()).apply()
    }

    fun saveScrollOffset(offsetPx: Int) {
        prefs.edit().putInt(KEY_SCROLL_OFFSET, offsetPx.coerceAtLeast(0)).apply()
    }

    companion object {
        private const val PREFS_NAME = "aegis_navigation_sidebar_prefs"
        private const val KEY_COLLAPSED = "sidebar_is_collapsed"
        private const val KEY_EXPANDED_DOMAINS = "sidebar_expanded_domains"
        private const val KEY_SCROLL_OFFSET = "sidebar_scroll_offset_px"
    }
}

/**
 * Authoritative catalog of all 16 primary Aegis modules organized cleanly across
 * 4 operational domains (4 modules per domain: Kernel, Storage, Workflows, SDLC).
 */
object AegisNavigationCatalog {

    val primaryModules: List<AegisNavModule> = listOf(
        // Domain 1: Kernel (4 modules)
        AegisNavModule(
            id = "workshop_spot",
            index = 1,
            domain = AegisNavDomain.KERNEL,
            title = "Genesis Workshop & SPOT",
            shortTitle = "Genesis",
            subtitle = "META II, PEG & 21-obj Epoch 0",
            icon = Icons.Rounded.Hub,
            testTag = "nav_view_workshop_spot",
            badge = "M3",
            destination = AegisNavDestination.Workbench("workshop_spot"),
        ),
        AegisNavModule(
            id = "genesis_route_map",
            index = 2,
            domain = AegisNavDomain.KERNEL,
            title = "Genesis & Route Map",
            shortTitle = "Route Map",
            subtitle = "Boot pipeline & system packager",
            icon = Icons.Rounded.Route,
            testTag = "nav_view_genesis_route_map",
            badge = "BOOT",
            destination = AegisNavDestination.Workbench("genesis_route_map"),
        ),
        AegisNavModule(
            id = "kernel-control",
            index = 3,
            domain = AegisNavDomain.KERNEL,
            title = "Kernel & Clean-Room",
            shortTitle = "Control Plane",
            subtitle = "Piumarta vtables & ternary slots",
            icon = Icons.Rounded.Memory,
            testTag = "nav_studio_kernel-control",
            badge = "05",
            destination = AegisNavDestination.Studio("kernel-control", subTabIndex = 0),
        ),
        AegisNavModule(
            id = "os-runtime",
            index = 4,
            domain = AegisNavDomain.KERNEL,
            title = "OS & Runtime Host",
            shortTitle = "OS Host",
            subtitle = "LFS 12.4 UKI & Thin-Host Mux",
            icon = Icons.Rounded.DeveloperBoard,
            testTag = "nav_studio_os-runtime",
            badge = "06",
            destination = AegisNavDestination.Studio("os-runtime", subTabIndex = 0),
        ),
        AegisNavModule(
            id = "admin_browser",
            index = 17,
            domain = AegisNavDomain.KERNEL,
            title = "Admin Tables & Unified API",
            shortTitle = "Admin Tables",
            subtitle = "Aegis admin tables, VTables & EventBus",
            icon = Icons.Rounded.TableChart,
            testTag = "nav_view_admin_browser",
            badge = "API",
            destination = AegisNavDestination.Workbench("admin_browser"),
        ),

        // Domain 2: Storage (4 modules)
        AegisNavModule(
            id = "storage-cas",
            index = 5,
            domain = AegisNavDomain.STORAGE,
            title = "S3 & IPFS CAS Vault",
            shortTitle = "S3 + CAS",
            subtitle = "Write-through eu-north-1 & IPFS",
            icon = Icons.Rounded.CloudSync,
            testTag = "nav_studio_storage-mesh",
            badge = "07",
            destination = AegisNavDestination.Studio("storage-mesh", subTabIndex = 0),
        ),
        AegisNavModule(
            id = "storage-tor",
            index = 6,
            domain = AegisNavDomain.STORAGE,
            title = "Tor Onion v3 Mesh",
            shortTitle = "Tor Mesh",
            subtitle = "Zero-IP Kademlia peer gossip",
            icon = Icons.Rounded.Public,
            testTag = "nav_studio_tor-mesh",
            badge = "07b",
            destination = AegisNavDestination.Studio("storage-mesh", subTabIndex = 1),
        ),
        AegisNavModule(
            id = "doc_store",
            index = 7,
            domain = AegisNavDomain.STORAGE,
            title = "Doc Store Tree",
            shortTitle = "Doc Store",
            subtitle = "137 authoritative docs / 11 dirs",
            icon = Icons.Rounded.Description,
            testTag = "nav_view_doc_store",
            badge = "137",
            destination = AegisNavDestination.Workbench("doc_store"),
        ),
        AegisNavModule(
            id = "ripple_audit",
            index = 8,
            domain = AegisNavDomain.STORAGE,
            title = "Ripple Audit Log",
            shortTitle = "Ripple Audit",
            subtitle = "Immutable epoch mutation trail",
            icon = Icons.Rounded.History,
            testTag = "nav_view_ripple_audit",
            badge = "PROV",
            destination = AegisNavDestination.Workbench("ripple_audit"),
        ),

        // Domain 3: Workflows (5 modules)
        AegisNavModule(
            id = "overview",
            index = 9,
            domain = AegisNavDomain.WORKFLOWS,
            title = "Command Overview",
            shortTitle = "Overview",
            subtitle = "Executive health & cloud blueprint",
            icon = Icons.Rounded.Dashboard,
            testTag = "nav_studio_overview",
            badge = "01",
            destination = AegisNavDestination.Studio("overview", subTabIndex = 0),
        ),
        AegisNavModule(
            id = "tableau_bi",
            index = 18,
            domain = AegisNavDomain.WORKFLOWS,
            title = "Tableau Unified BI",
            shortTitle = "Tableau BI",
            subtitle = "Single VizQL UI · Web · Android · iOS",
            icon = Icons.Rounded.BarChart,
            testTag = "nav_view_tableau_bi",
            badge = "BI",
            destination = AegisNavDestination.Workbench("tableau_bi"),
        ),
        AegisNavModule(
            id = "copilot",
            index = 10,
            domain = AegisNavDomain.WORKFLOWS,
            title = "AI Copilot",
            shortTitle = "Copilot",
            subtitle = "Firebase AI Logic · 11 live tools",
            icon = Icons.Rounded.AutoAwesome,
            testTag = "nav_view_copilot",
            badge = "02",
            destination = AegisNavDestination.Studio("copilot"),
        ),
        AegisNavModule(
            id = "workflow-studio",
            index = 11,
            domain = AegisNavDomain.WORKFLOWS,
            title = "Workflow Studio",
            shortTitle = "Workflows",
            subtitle = "Mastra DAGs, SDLC & BPMN/Maude",
            icon = Icons.Rounded.AccountTree,
            testTag = "nav_studio_workflow-studio",
            badge = "03",
            destination = AegisNavDestination.Studio("workflow-studio", subTabIndex = 0),
        ),
        AegisNavModule(
            id = "ecosystem",
            index = 12,
            domain = AegisNavDomain.WORKFLOWS,
            title = "Plugins & Licensing",
            shortTitle = "Plugins",
            subtitle = "@aegis-itsm/* hot-swap & BYOC",
            icon = Icons.Rounded.Storefront,
            testTag = "nav_studio_ecosystem",
            badge = "09",
            destination = AegisNavDestination.Studio("ecosystem", subTabIndex = 0),
        ),

        // Domain 4: SDLC (4 modules)
        AegisNavModule(
            id = "delivery-specs",
            index = 13,
            domain = AegisNavDomain.SDLC,
            title = "Delivery & Specs",
            shortTitle = "Delivery",
            subtitle = "Kanban WIP, 36 LLDs & Spec Matrix",
            icon = Icons.Rounded.ViewKanban,
            testTag = "nav_studio_delivery-specs",
            badge = "04",
            destination = AegisNavDestination.Studio("delivery-specs", subTabIndex = 0),
        ),
        AegisNavModule(
            id = "quality-security",
            index = 14,
            domain = AegisNavDomain.SDLC,
            title = "Quality & Security",
            shortTitle = "Quality",
            subtitle = "Mutation gate & token leak audit",
            icon = Icons.Rounded.Security,
            testTag = "nav_studio_quality-security",
            badge = "08",
            destination = AegisNavDestination.Studio("quality-security", subTabIndex = 0),
        ),
        AegisNavModule(
            id = "standards",
            index = 15,
            domain = AegisNavDomain.SDLC,
            title = "Standards Library",
            shortTitle = "Standards",
            subtitle = "72 ISO/IEC/IEEE specifications",
            icon = Icons.Rounded.FactCheck,
            testTag = "nav_view_standards",
            badge = "72",
            destination = AegisNavDestination.Workbench("standards"),
        ),
        AegisNavModule(
            id = "adr_registry",
            index = 16,
            domain = AegisNavDomain.SDLC,
            title = "ADR Registry",
            shortTitle = "ADRs",
            subtitle = "29 architecture decision records",
            icon = Icons.Rounded.Gavel,
            testTag = "nav_view_adr_registry",
            badge = "29",
            destination = AegisNavDestination.Workbench("adr_registry"),
        ),
    )

    fun modulesForDomain(domain: AegisNavDomain): List<AegisNavModule> =
        primaryModules.filter { it.domain == domain }

    fun findById(id: String): AegisNavModule? =
        primaryModules.firstOrNull { it.id == id }

    /**
     * Resolves the currently active [AegisNavModule.id] from the root Workbench & Studio states.
     */
    fun resolveActiveModuleId(
        primaryViewId: String,
        studioRouteId: String,
        studioSubTabIndex: Int = 0,
    ): String {
        if (primaryViewId == "copilot") return "copilot"
        if (primaryViewId != "studio") {
            return primaryModules.firstOrNull {
                val dest = it.destination
                dest is AegisNavDestination.Workbench && dest.primaryViewId == primaryViewId
            }?.id ?: "workshop_spot"
        }
        if (studioRouteId == "storage-mesh") {
            return if (studioSubTabIndex == 1) "storage-tor" else "storage-cas"
        }
        return primaryModules.firstOrNull {
            val dest = it.destination
            dest is AegisNavDestination.Studio && dest.routeId == studioRouteId
        }?.id ?: "overview"
    }

    /**
     * Resolves the active [AegisNavDomain] for the current selection.
     */
    fun resolveActiveDomain(
        primaryViewId: String,
        studioRouteId: String,
        studioSubTabIndex: Int = 0,
    ): AegisNavDomain {
        val activeId = resolveActiveModuleId(primaryViewId, studioRouteId, studioSubTabIndex)
        return findById(activeId)?.domain ?: AegisNavDomain.KERNEL
    }
}
