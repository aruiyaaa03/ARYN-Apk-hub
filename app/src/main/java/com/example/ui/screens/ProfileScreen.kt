package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DeveloperSubscription
import com.example.data.UserProfile
import com.example.ui.components.StatusPill
import com.example.ui.theme.ArynAmberDark
import com.example.ui.theme.ArynCobaltDark
import com.example.ui.theme.ArynEmeraldDark

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    userEmail: String?,
    subscription: DeveloperSubscription?,
    isAdminUser: Boolean,
    darkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onOpenDeveloperStudio: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onSignOut: () -> Unit
) {
    var showEditName by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var showSupport by remember { mutableStateOf(false) }

    val displayName = userProfile?.displayName?.ifBlank { "ARYN User" } ?: "ARYN User"
    val roleLabel = when {
        isAdminUser -> "super_admin"
        subscription?.hasActiveAccess() == true -> "developer"
        else -> userProfile?.role ?: "user"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Account & Ecosystem",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // User Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "A",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = userProfile?.email ?: userEmail ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(roleLabel)
                            if (subscription?.hasActiveAccess() == true) {
                                StatusPill(if (subscription.lifetimeMember) "lifetime" else "active")
                            }
                        }
                    }
                    IconButton(onClick = { showEditName = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit display name")
                    }
                }
            }
        }

        // Developer Studio Entry
        item {
            ProfileNavTile(
                icon = Icons.Filled.Code,
                accent = ArynEmeraldDark,
                title = "Developer Studio",
                subtitle = when {
                    subscription?.lifetimeMember == true && subscription.status == "active" ->
                        "Lifetime Member • Publish apps & manage earnings"
                    subscription?.hasActiveAccess() == true ->
                        "Quarterly Active • Upload builds & track sales"
                    subscription?.isExpiredNow() == true ->
                        "Membership Expired • Renew to upload new builds"
                    else ->
                        "Apply: ৳200 / 90 days or ৳799 Lifetime • 5% fee"
                },
                onClick = onOpenDeveloperStudio,
                modifier = Modifier.testTag("open_developer_studio_tile")
            )
        }

        // Strictly Role-Gated Admin Console Entry
        if (isAdminUser) {
            item {
                ProfileNavTile(
                    icon = Icons.Filled.AdminPanelSettings,
                    accent = ArynAmberDark,
                    title = "Admin Control Panel",
                    subtitle = "Verify payments, approve apps, edit Nagad/Upay/bKash, payouts & audit logs",
                    onClick = onOpenAdminConsole,
                    modifier = Modifier.testTag("open_admin_console_tile")
                )
            }
        }

        // Theme Toggle
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.DarkMode, contentDescription = null, tint = ArynCobaltDark)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dark Mode", style = MaterialTheme.typography.titleSmall)
                        Text("Toggle premium obsidian dark or crisp light theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = darkTheme,
                        onCheckedChange = onToggleTheme,
                        modifier = Modifier.testTag("theme_switch")
                    )
                }
            }
        }

        item {
            ProfileNavTile(
                icon = Icons.Filled.Description,
                accent = ArynCobaltDark,
                title = "Terms, Membership & Privacy Policy",
                subtitle = "5% commission, expiry policy, package integrity & data privacy",
                onClick = { showTerms = true }
            )
        }

        item {
            ProfileNavTile(
                icon = Icons.Filled.SupportAgent,
                accent = ArynEmeraldDark,
                title = "Support & Verification Help",
                subtitle = "Payment verification inquiries & developer onboarding",
                onClick = { showSupport = true }
            )
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Sign out of ARYN App Store")
            }
        }
    }

    if (showEditName) {
        var nameInput by remember { mutableStateOf(displayName) }
        AlertDialog(
            onDismissRequest = { showEditName = false },
            title = { Text("Update Display Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(80) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = nameInput.trim().length >= 2,
                    onClick = {
                        showEditName = false
                        onUpdateDisplayName(nameInput)
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditName = false }) { Text("Cancel") }
            }
        )
    }

    if (showTerms) {
        AlertDialog(
            onDismissRequest = { showTerms = false },
            title = { Text("Terms & Policy — ARYN ZYQOR") },
            text = {
                Text(
                    "• Developer Membership: Quarterly plan costs ৳200 for 90 days; Lifetime plan costs ৳799 one-time.\n\n" +
                        "• Expiry Policy: Expired quarterly members cannot create or upload new builds, while existing published apps and buyer entitlements remain valid.\n\n" +
                        "• Platform Commission: A 5% commission applies ONLY to successful paid application sales (never to memberships or free apps).\n\n" +
                        "• Security & Ownership: Developers remain responsible for package authenticity and copyright. Pending manual payments never grant permissions before Admin verification.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showTerms = false }) { Text("Close") }
            }
        )
    }

    if (showSupport) {
        AlertDialog(
            onDismissRequest = { showSupport = false },
            title = { Text("ARYN App Store Support") },
            text = {
                Text(
                    "For manual payment verification, membership renewals, or app review inquiries, check the Alerts tab in My Library for real-time status updates and official Admin notes. No personal contact details are publicly exposed on this platform.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showSupport = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ProfileNavTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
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
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
