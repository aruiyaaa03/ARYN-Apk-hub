package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplicationListing
import com.example.data.MarketplaceLogic
import com.example.data.UiState
import com.example.ui.components.AppArtworkTile
import com.example.ui.components.ArynLogoMark
import com.example.ui.components.BdtPriceChip
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatCard
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ArynAmberDark
import com.example.ui.theme.ArynCyan
import com.example.ui.theme.ArynEmeraldDark

@Composable
fun HomeStoreScreen(
    appsState: UiState<List<ApplicationListing>>,
    selectedPlatform: String,
    unreadNotifications: Int,
    isAdminUser: Boolean,
    onPlatformSelected: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenApp: (ApplicationListing) -> Unit,
    onSeedCatalog: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArynLogoMark(size = 36.dp)
                    Column {
                        Text(
                            text = "ARYN App Store",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "BY ARYN ZYQOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArynCyan
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_icon_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search apps")
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge { Text(unreadNotifications.coerceAtMost(99).toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (unreadNotifications > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                contentDescription = "Notifications"
                            )
                        }
                    }
                }
            }
        }

        // Hero Banner Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(190.dp)
                    .clickable(onClick = onOpenSearch)
                    .testTag("hero_banner_card"),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_marketplace_1797668999712),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE60A0D14),
                                        Color(0xB30A0D14),
                                        Color(0x330A0D14)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ArynEmeraldDark.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ArynEmeraldDark.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "MULTI-PLATFORM • SHA-256 VERIFIED",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6EE7B7),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Ship & Download\nEvery OS in One Store",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Android • Windows • macOS • Linux • iOS",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }
        }

        // Quick Search Bar Affordance
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable(onClick = onOpenSearch)
                    .testTag("home_search_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Search apps, developers, .apk, .exe, .dmg...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Platform Chips
        item {
            val platforms = listOf("all") + MarketplaceLogic.PLATFORMS
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(platforms) { platform ->
                    val isSelected = selectedPlatform == platform
                    FilterChip(
                        selected = isSelected,
                        onClick = { onPlatformSelected(platform) },
                        label = {
                            Text(
                                text = if (platform == "all") "All OS" else MarketplaceLogic.formatPlatformLabel(platform),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("platform_chip_$platform")
                    )
                }
            }
        }

        when (appsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Storefront,
                        title = "Unable to load store",
                        subtitle = appsState.message
                    )
                }
            }
            is UiState.Success -> {
                val allApps = appsState.data
                val filtered = if (selectedPlatform == "all") {
                    allApps
                } else {
                    allApps.filter { app -> app.supportedPlatforms.any { it.equals(selectedPlatform, true) } }
                }

                if (allApps.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Storefront,
                            title = "Marketplace is ready",
                            subtitle = if (isAdminUser) {
                                "No published applications yet. Open Profile → Admin Control Panel to upload/publish a real app with an HTTPS APK link, or add sample preview listings below."
                            } else {
                                "Verified applications will appear here once approved by ARYN Admins."
                            },
                            action = if (isAdminUser) {
                                {
                                    Button(
                                        onClick = onSeedCatalog,
                                        modifier = Modifier.testTag("seed_catalog_button")
                                    ) {
                                        Text("Add Sample Preview Listings")
                                    }
                                }
                            } else null
                        )
                    }
                } else {
                    // Marketplace Statistics
                    item {
                        val totalDownloads = allApps.sumOf { it.downloadCount }
                        val freeCount = allApps.count { it.pricingType == "free" }
                        val paidCount = allApps.count { it.pricingType == "paid" }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatCard(
                                label = "Published",
                                value = "${allApps.size}",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            StatCard(
                                label = "Downloads",
                                value = "$totalDownloads",
                                accent = ArynCyan,
                                modifier = Modifier.weight(1f)
                            )
                            StatCard(
                                label = "Free / Paid",
                                value = "$freeCount / $paidCount",
                                accent = ArynEmeraldDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Featured Carousel
                    val featured = filtered.filter { it.featured }
                    if (featured.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Featured Software",
                                subtitle = "Editor-picked verified multi-platform releases"
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(featured, key = { "feat_${it.id}" }) { app ->
                                    FeaturedAppCard(app = app, onClick = { onOpenApp(app) })
                                }
                            }
                        }
                    }

                    // Popular / All Matching Applications
                    item {
                        SectionHeader(
                            title = if (selectedPlatform == "all") "Popular Applications" else "${MarketplaceLogic.formatPlatformLabel(selectedPlatform)} Applications",
                            subtitle = "${filtered.size} verified listing${if (filtered.size == 1) "" else "s"}"
                        )
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Filled.Storefront,
                                title = "No ${MarketplaceLogic.formatPlatformLabel(selectedPlatform)} apps yet",
                                subtitle = "Switch to All OS to browse other platform releases."
                            )
                        }
                    } else {
                        items(filtered.sortedByDescending { it.downloadCount }, key = { it.id }) { app ->
                            AppListRowCard(
                                app = app,
                                onClick = { onOpenApp(app) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    // Free / Paid split sections when browsing All
                    if (selectedPlatform == "all") {
                        val paidApps = allApps.filter { it.pricingType == "paid" }
                        if (paidApps.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Premium Paid Apps",
                                    subtitle = "Manual Nagad/Upay verification • 5% platform fee"
                                )
                            }
                            items(paidApps, key = { "paid_${it.id}" }) { app ->
                                AppListRowCard(
                                    app = app,
                                    onClick = { onOpenApp(app) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedAppCard(app: ApplicationListing, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(268.dp)
            .clickable(onClick = onClick)
            .testTag("featured_app_${app.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppArtworkTile(iconKey = app.iconKey, appName = app.name, size = 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.verified) VerifiedBadge()
                    }
                    Text(
                        text = app.developerName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BdtPriceChip(pricingType = app.pricingType, priceBdt = app.priceBdt)
                }
            }
            Text(
                text = app.shortDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(app.supportedPlatforms.take(4)) { plat ->
                    PlatformBadge(platform = plat, compact = true)
                }
            }
        }
    }
}

@Composable
fun AppListRowCard(
    app: ApplicationListing,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("app_card_${app.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppArtworkTile(iconKey = app.iconKey, appName = app.name, size = 56.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.verified) VerifiedBadge()
                }
                Text(
                    text = "${app.developerName} • ${app.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = ArynAmberDark,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format("%.1f", app.ratingAvg),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${app.downloadCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "v${app.currentVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    app.supportedPlatforms.take(3).forEach { plat ->
                        PlatformBadge(platform = plat, compact = true)
                    }
                    if (app.supportedPlatforms.size > 3) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "+${app.supportedPlatforms.size - 3}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            BdtPriceChip(pricingType = app.pricingType, priceBdt = app.priceBdt)
        }
    }
}
