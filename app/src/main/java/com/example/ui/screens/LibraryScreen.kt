package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DownloadRecord
import com.example.data.MarketplaceLogic
import com.example.data.Purchase
import com.example.data.UiState
import com.example.data.UserNotification
import com.example.data.WishlistItem
import com.example.ui.components.BdtPriceChip
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PlatformBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.ArynAmberDark
import com.example.ui.theme.ArynCyan

@Composable
fun LibraryScreen(
    downloadsState: UiState<List<DownloadRecord>>,
    purchasesState: UiState<List<Purchase>>,
    wishlistState: UiState<List<WishlistItem>>,
    notificationsState: UiState<List<UserNotification>>,
    initialTab: Int = 0,
    onMarkNotificationRead: (String) -> Unit,
    onOpenWishlistApp: (String) -> Unit,
    onRemoveWishlist: (String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val tabs = listOf("Downloads", "Saved", "Purchases", "Alerts")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Text(
            text = "My Library",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                when (downloadsState) {
                    is UiState.Loading -> LoadingBox()
                    is UiState.Error -> EmptyStateView(Icons.Filled.Download, "Downloads unavailable", downloadsState.message, modifier = Modifier.padding(top = 16.dp))
                    is UiState.Success -> {
                        val list = downloadsState.data
                        if (list.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Filled.Download,
                                title = "No downloads yet",
                                subtitle = "Apps you download from ARYN App Store will appear here with platform and version records.",
                                modifier = Modifier.padding(top = 20.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(list, key = { it.id }) { dl ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(Icons.Filled.Download, contentDescription = null, tint = ArynCyan, modifier = Modifier.size(24.dp))
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(dl.applicationName, style = MaterialTheme.typography.titleSmall)
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    PlatformBadge(dl.platform, compact = true)
                                                    Text("v${dl.versionName} • ${dl.packageFormat} • ${dl.fileSizeMb} MB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Text(MarketplaceLogic.formatDateTime(dl.downloadedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                when (wishlistState) {
                    is UiState.Loading -> LoadingBox()
                    is UiState.Error -> EmptyStateView(Icons.Filled.Bookmark, "Saved list unavailable", wishlistState.message, modifier = Modifier.padding(top = 16.dp))
                    is UiState.Success -> {
                        val list = wishlistState.data
                        if (list.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Filled.Bookmark,
                                title = "No saved apps yet",
                                subtitle = "Tap the bookmark icon on any app details page to save it to your wishlist.",
                                modifier = Modifier.padding(top = 20.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(list, key = { it.applicationId }) { item ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenWishlistApp(item.applicationId) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(Icons.Filled.Bookmark, contentDescription = null, tint = ArynAmberDark, modifier = Modifier.size(24.dp))
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(item.applicationName, style = MaterialTheme.typography.titleSmall)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(item.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    BdtPriceChip(pricingType = item.pricingType, priceBdt = item.priceBdt)
                                                }
                                            }
                                            IconButton(onClick = { onRemoveWishlist(item.applicationId) }) {
                                                Icon(Icons.Filled.BookmarkRemove, contentDescription = "Remove ${item.applicationName}")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                when (purchasesState) {
                    is UiState.Loading -> LoadingBox()
                    is UiState.Error -> EmptyStateView(Icons.Filled.ReceiptLong, "Purchases unavailable", purchasesState.message, modifier = Modifier.padding(top = 16.dp))
                    is UiState.Success -> {
                        val list = purchasesState.data
                        if (list.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Filled.ReceiptLong,
                                title = "No purchases yet",
                                subtitle = "Paid application receipts and verification status appear here.",
                                modifier = Modifier.padding(top = 20.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(list, key = { it.id }) { p ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(p.applicationName, style = MaterialTheme.typography.titleSmall)
                                                StatusPill(p.status)
                                            }
                                            Text(
                                                "${MarketplaceLogic.formatBdt(p.grossAmountBdt)} • ${p.paymentMethod.uppercase()} • TrxID: ${p.transactionId}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "Commission snapshot: ${p.commissionRatePercent}% (${MarketplaceLogic.formatBdt(p.commissionAmountBdt)}) • Dev net: ${MarketplaceLogic.formatBdt(p.developerNetBdt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(MarketplaceLogic.formatDateTime(p.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                when (notificationsState) {
                    is UiState.Loading -> LoadingBox()
                    is UiState.Error -> EmptyStateView(Icons.Filled.Notifications, "Alerts unavailable", notificationsState.message, modifier = Modifier.padding(top = 16.dp))
                    is UiState.Success -> {
                        val list = notificationsState.data
                        if (list.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Filled.Notifications,
                                title = "All caught up",
                                subtitle = "Membership approvals, app reviews, purchase confirmations, and payout alerts appear here.",
                                modifier = Modifier.padding(top = 20.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(list, key = { it.id }) { n ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (n.readState) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (n.readState) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (!n.readState) onMarkNotificationRead(n.id)
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    n.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = if (n.readState) FontWeight.Medium else FontWeight.Bold
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                StatusPill(n.type)
                                            }
                                            Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(MarketplaceLogic.formatDateTime(n.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingBox() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalArrangement = Arrangement.Center
    ) { CircularProgressIndicator() }
}
