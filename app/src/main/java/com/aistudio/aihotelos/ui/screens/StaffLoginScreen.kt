package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.aihotelos.data.RoleAuthManager
import com.aistudio.aihotelos.data.RoleAuthStoreState
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.DeepSidebarForest

/**
 * Role-Based Staff Login dialog supporting all 8 access levels (`super_admin` through `maintenance`).
 *
 * Security notes:
 * - Zero hardcoded passwords are shipped in the app binary.
 * - Unclaimed role accounts use a one-time first-run password setup (hashed locally via PBKDF2-HMAC-SHA256).
 * - Clerk SSO is honestly noted as not connected in this offline Android build.
 */
@Composable
fun StaffLoginDialog(
    authState: RoleAuthStoreState,
    authBusy: Boolean,
    authError: String?,
    allowDismiss: Boolean,
    initialEmail: String = "",
    onSignIn: (email: String, password: String) -> Unit,
    onClaimPassword: (email: String, newPassword: String, confirmPassword: String) -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Direct Login, 1 = Clerk SSO Info
    var email by remember(initialEmail) {
        mutableStateOf(initialEmail.ifBlank { authState.signedInEmail ?: StaffRole.SUPER_ADMIN.directoryEmail })
    }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val matchedRole = remember(email) { StaffRole.fromEmail(email) }
    val isClaimed = remember(email, authState) { authState.hasPassword(email) }
    val needsSetup = matchedRole != null && !isClaimed

    Dialog(
        onDismissRequest = { if (allowDismiss) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xFF0E2623), DeepSidebarForest)))
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill("DSCYBER · ROLE ACCESS", PillTone.GOLD, Icons.Rounded.Security)
                            if (allowDismiss) {
                                IconButton(onClick = onDismiss) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close login", tint = Color(0xFFFCFBF4))
                                }
                            }
                        }
                        Text(
                            text = "Role-Based Staff Sign In",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFFCFBF4)
                        )
                        Text(
                            text = "Select one of the 8 hotel role accounts. Passwords are never hardcoded — set your own strong password on first use.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5DED4)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Tab selector: Direct Login vs Clerk Sign In status
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LoginTabPill(
                                    label = "Direct Login",
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    modifier = Modifier.weight(1f).testTag("login_tab_direct")
                                )
                                LoginTabPill(
                                    label = "Clerk Sign In",
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    modifier = Modifier.weight(1f).testTag("login_tab_clerk")
                                )
                            }
                        }
                    }

                    if (selectedTab == 1) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("Clerk SSO Not Linked in This Build", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        "Clerk authentication requires a live Clerk tenant, redirect domain, and backend session verifier. This standalone Android build stores hashed role passwords securely on-device using PBKDF2-HMAC-SHA256 instead.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { selectedTab = 0 },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Text("Use Direct Login Instead")
                                    }
                                }
                            }
                        }
                    } else {
                        // Role quick-pick directory chips
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "SELECT ROLE ACCOUNT (${StaffRole.entries.size} ACCESS LEVELS)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    StaffRole.entries.forEach { role ->
                                        val isChosen = email.trim().equals(role.directoryEmail, ignoreCase = true)
                                        val claimed = authState.hasPassword(role.directoryEmail)
                                        FilterChip(
                                            selected = isChosen,
                                            onClick = {
                                                email = role.directoryEmail
                                                password = ""
                                                confirmPassword = ""
                                                onClearError()
                                            },
                                            label = {
                                                Text(
                                                    text = "${role.displayLabel}" + if (claimed) " · Set" else " · New"
                                                )
                                            },
                                            modifier = Modifier.testTag("login_role_chip_${role.accessLevel}")
                                        )
                                    }
                                }
                            }
                        }

                        // Sign-in / First-run setup card
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                            ) {
                                                Icon(
                                                    imageVector = if (needsSetup) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Lock,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = if (needsSetup) "First-Time Password Setup" else "Account Sign In",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = matchedRole?.let { "${it.displayLabel} (L${it.rank} · ${it.accessLevel})" }
                                                        ?: "Enter a registered role email",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (matchedRole != null) {
                                            StatusPill(
                                                text = if (needsSetup) "Unclaimed" else "Protected",
                                                tone = if (needsSetup) PillTone.AMBER else PillTone.EMERALD
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = email,
                                        onValueChange = {
                                            email = it
                                            onClearError()
                                        },
                                        label = { Text("Role Email") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        modifier = Modifier.fillMaxWidth().testTag("login_email_input")
                                    )

                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            onClearError()
                                        },
                                        label = { Text(if (needsSetup) "Create Password (min ${RoleAuthManager.MIN_PASSWORD_LENGTH} chars)" else "Password") },
                                        singleLine = true,
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        trailingIcon = {
                                            IconButton(onClick = { showPassword = !showPassword }) {
                                                Icon(
                                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                                    )

                                    if (needsSetup) {
                                        OutlinedTextField(
                                            value = confirmPassword,
                                            onValueChange = {
                                                confirmPassword = it
                                                onClearError()
                                            },
                                            label = { Text("Confirm Password") },
                                            singleLine = true,
                                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            modifier = Modifier.fillMaxWidth().testTag("login_confirm_password_input")
                                        )
                                        Text(
                                            text = "Security tip: Use a fresh, unique password (letters + numbers). Rotate any password previously shared in chat.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (!authError.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = authError,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (needsSetup) {
                                                onClaimPassword(email, password, confirmPassword)
                                            } else {
                                                onSignIn(email, password)
                                            }
                                        },
                                        enabled = !authBusy && matchedRole != null && password.isNotBlank() && (!needsSetup || confirmPassword.isNotBlank()),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("login_submit_button")
                                    ) {
                                        if (authBusy) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Verifying…")
                                        } else {
                                            Text(if (needsSetup) "Set Password & Sign In" else "Sign In")
                                        }
                                    }
                                }
                            }
                        }

                        // Compact directory reference table (emails + access levels ONLY — NO passwords!)
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "ACCOUNT DIRECTORY (TAP TO SELECT)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    StaffRole.entries.forEach { role ->
                                        val claimed = authState.hasPassword(role.directoryEmail)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    email = role.directoryEmail
                                                    password = ""
                                                    confirmPassword = ""
                                                    onClearError()
                                                }
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${role.displayLabel} · ${role.accessLevel}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = role.directoryEmail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                text = if (claimed) "Set" else "Setup",
                                                tone = if (claimed) PillTone.EMERALD else PillTone.NEUTRAL
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (allowDismiss) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
                            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Continue Current Session")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.heightIn(min = 48.dp).clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
