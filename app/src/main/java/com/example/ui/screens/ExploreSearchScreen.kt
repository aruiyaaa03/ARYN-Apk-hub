package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ApplicationListing
import com.example.data.MarketplaceLogic
import com.example.data.UiState
import com.example.ui.components.EmptyStateView

@Composable
fun ExploreSearchScreen(
    appsState: UiState<List<ApplicationListing>>,
    searchQuery: String,
    selectedPlatform: String,
    selectedCategory: String,
    selectedPricing: String,
    onSearchChanged: (String) -> Unit,
    onPlatformSelected: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onPricingSelected: (String) -> Unit,
    onOpenApp: (ApplicationListing) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Explore Marketplace",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text("Search apps, formats (.apk, .exe, .dmg), developers...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )
        }

        // Pricing filter
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("all" to "All Prices", "free" to "Free", "paid" to "Paid")) { (key, label) ->
                FilterChip(
                    selected = selectedPricing == key,
                    onClick = { onPricingSelected(key) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("pricing_chip_$key")
                )
            }
        }

        // Platform filter
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("all") + MarketplaceLogic.PLATFORMS) { plat ->
                FilterChip(
                    selected = selectedPlatform == plat,
                    onClick = { onPlatformSelected(plat) },
                    label = {
                        Text(if (plat == "all") "All OS" else MarketplaceLogic.formatPlatformLabel(plat))
                    }
                )
            }
        }

        // Category filter
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("All") + MarketplaceLogic.CATEGORIES) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onCategorySelected(cat) },
                    label = { Text(cat) }
                )
            }
        }

        when (appsState) {
            is UiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                EmptyStateView(
                    icon = Icons.Filled.SearchOff,
                    title = "Search unavailable",
                    subtitle = appsState.message,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
            is UiState.Success -> {
                val q = searchQuery.trim().lowercase()
                val results = appsState.data.filter { app ->
                    val matchesQuery = q.isEmpty() ||
                        app.name.lowercase().contains(q) ||
                        app.shortDescription.lowercase().contains(q) ||
                        app.developerName.lowercase().contains(q) ||
                        app.packageFormat.lowercase().contains(q) ||
                        app.supportedPlatforms.any { it.lowercase().contains(q) } ||
                        app.builds.any { it.packageFormat.lowercase().contains(q) }
                    val matchesPlatform = selectedPlatform == "all" ||
                        app.supportedPlatforms.any { it.equals(selectedPlatform, true) }
                    val matchesCategory = selectedCategory == "All" ||
                        app.category.equals(selectedCategory, true)
                    val matchesPricing = selectedPricing == "all" ||
                        app.pricingType.equals(selectedPricing, true)
                    matchesQuery && matchesPlatform && matchesCategory && matchesPricing
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${results.size} result${if (results.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (results.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Filled.SearchOff,
                                title = "No matching apps",
                                subtitle = "Try clearing filters or searching by platform name or package format."
                            )
                        }
                    } else {
                        items(results, key = { it.id }) { app ->
                            AppListRowCard(app = app, onClick = { onOpenApp(app) })
                        }
                    }
                }
            }
        }
    }
}
