package com.example.studio.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.navigation.AegisNavDomain

/**
 * The 4 canonical operational domains shared with [AegisNavDomain]:
 * - KERNEL    -> Piumarta control plane, clean-room ternary slots, LFS 12.4 OS & Thin-Host Mux
 * - STORAGE   -> S3 + IPFS CAS vault & Tor Onion v3 Kademlia peer mesh
 * - WORKFLOWS -> Command Overview, AI Copilot, Workflow Studio (Mastra/SDLC/Maude) & Plugins
 * - SDLC      -> Delivery & Specs (Kanban/36 LLDs/Matrix) & Quality & Security (Gates/Audit)
 */
enum class StudioCategory(
    val domain: AegisNavDomain,
    val label: String,
    val shortLabel: String,
) {
    KERNEL(AegisNavDomain.KERNEL, "Kernel", "Kernel"),
    STORAGE(AegisNavDomain.STORAGE, "Storage", "Storage"),
    WORKFLOWS(AegisNavDomain.WORKFLOWS, "Workflows", "Workflows"),
    SDLC(AegisNavDomain.SDLC, "SDLC", "SDLC"),
}

/**
 * 9-hub Studio navigation model aligned to the 4 domains ([StudioCategory])
 * and mapped 1-to-1 to TV remote numeric keys 1..9.
 */
enum class StudioView(
    val routeId: String,
    val channel: Int,
    val title: String,
    val shortLabel: String,
    val category: StudioCategory,
    val icon: ImageVector,
    val subTabs: List<String> = emptyList(),
) {
    // Workflows domain
    OVERVIEW(
        routeId = "overview",
        channel = 1,
        title = "Command Overview",
        shortLabel = "Overview",
        category = StudioCategory.WORKFLOWS,
        icon = Icons.Rounded.Dashboard,
        subTabs = listOf("Executive Health", "Hybrid Blueprint"),
    ),
    COPILOT(
        routeId = "copilot",
        channel = 2,
        title = "AI Copilot",
        shortLabel = "Copilot",
        category = StudioCategory.WORKFLOWS,
        icon = Icons.Rounded.AutoAwesome,
    ),
    WORKFLOW_STUDIO(
        routeId = "workflow-studio",
        channel = 3,
        title = "Workflow Studio",
        shortLabel = "Workflows",
        category = StudioCategory.WORKFLOWS,
        icon = Icons.Rounded.AccountTree,
        subTabs = listOf("Mastra DAGs", "SDLC Instances", "BPMN & Maude"),
    ),

    // SDLC domain
    DELIVERY_SPECS(
        routeId = "delivery-specs",
        channel = 4,
        title = "Delivery & Specs",
        shortLabel = "Delivery",
        category = StudioCategory.SDLC,
        icon = Icons.Rounded.ViewKanban,
        subTabs = listOf("Kanban Board", "36 LLDs Studio", "Spec Matrix"),
    ),

    // Kernel domain
    KERNEL_CONTROL(
        routeId = "kernel-control",
        channel = 5,
        title = "Kernel & Clean-Room",
        shortLabel = "Kernel",
        category = StudioCategory.KERNEL,
        icon = Icons.Rounded.Memory,
        subTabs = listOf("Control Plane", "Clean-Room Ternary"),
    ),
    OS_RUNTIME(
        routeId = "os-runtime",
        channel = 6,
        title = "OS & Runtime Host",
        shortLabel = "OS Host",
        category = StudioCategory.KERNEL,
        icon = Icons.Rounded.DeveloperBoard,
        subTabs = listOf("LFS 12.4 Appliance", "Thin-Host Mux"),
    ),

    // Storage domain
    STORAGE_MESH(
        routeId = "storage-mesh",
        channel = 7,
        title = "Storage & Mesh",
        shortLabel = "Storage",
        category = StudioCategory.STORAGE,
        icon = Icons.Rounded.Storage,
        subTabs = listOf("S3 + IPFS CAS", "Tor Onion v3 Mesh"),
    ),

    // SDLC domain
    QUALITY_SECURITY(
        routeId = "quality-security",
        channel = 8,
        title = "Quality & Security",
        shortLabel = "Quality",
        category = StudioCategory.SDLC,
        icon = Icons.Rounded.Security,
        subTabs = listOf("Gate Simulator", "Token & Cache Audit"),
    ),

    // Workflows domain
    ECOSYSTEM(
        routeId = "ecosystem",
        channel = 9,
        title = "Plugins & Licensing",
        shortLabel = "Plugins",
        category = StudioCategory.WORKFLOWS,
        icon = Icons.Rounded.Storefront,
        subTabs = listOf("Plugin Marketplace", "BYOC Licensing"),
    ),
    ;

    fun next(): StudioView {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    fun previous(): StudioView {
        val list = entries
        return list[(ordinal - 1 + list.size) % list.size]
    }
}
