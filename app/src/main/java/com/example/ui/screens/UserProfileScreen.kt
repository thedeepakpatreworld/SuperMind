package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AgentRole
import com.example.ui.components.IdeCard
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TagBadge
import com.example.ui.components.agentRoleColor
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun UserProfileScreen(
    state: DevMindUiState,
    onBack: () -> Unit,
    onSaveProfile: (displayName: String, bio: String, preferredRole: AgentRole) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val authUser = remember { com.example.core.firebase.FirebaseAvailability.currentUserOrNull() }
    val cloudProfile = state.cloudProfile

    var displayName by remember(cloudProfile?.displayName, authUser?.displayName) {
        mutableStateOf(cloudProfile?.displayName?.ifBlank { authUser?.displayName.orEmpty() } ?: authUser?.displayName.orEmpty())
    }
    var bio by remember(cloudProfile?.bio) {
        mutableStateOf(cloudProfile?.bio ?: "Autonomous Software Engineer")
    }
    var preferredRole by remember(cloudProfile?.preferredRole) {
        mutableStateOf(AgentRole.fromName(cloudProfile?.preferredRole ?: AgentRole.ARCHITECT.name))
    }

    val isPreview = LocalInspectionMode.current

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        SubScreenTopBar(
            title = "User Profile",
            subtitle = "Google Identity & Cloud Firestore profile",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                IdeCard(borderColor = CyberCyan.copy(alpha = 0.35f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .border(2.dp, CyberCyan.copy(alpha = 0.7f), CircleShape)
                                .background(SlateElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            val photoUrl = authUser?.photoUrl?.toString()
                            if (!isPreview && !photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = "Developer avatar",
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(R.drawable.img_devmind_avatar_1798496224308),
                                    error = painterResource(R.drawable.img_devmind_avatar_1798496224308),
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.img_devmind_avatar_1798496224308),
                                    contentDescription = "Developer avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Text(
                            text = displayName.ifBlank { "Developer" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = authUser?.email ?: "Signed in with Google",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TagBadge("GOOGLE AUTH", EmeraldPulse, EmeraldPulse.copy(alpha = 0.14f))
                            TagBadge(
                                "${state.cloudProjects.size} CLOUD PROJECTS",
                                CyberCyan,
                                CyberCyanDim
                            )
                        }
                    }
                }
            }

            item {
                IdeCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                            Text("Synced Engineer Profile", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = CyberCyan,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = { Text("Engineering Bio / Focus") },
                            minLines = 2,
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = CyberCyan,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("profile_bio_input")
                        )

                        Text("Preferred Default Agent", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AgentRole.entries.forEach { role ->
                                val selected = role == preferredRole
                                val accent = agentRoleColor(role)
                                FilterChip(
                                    selected = selected,
                                    onClick = { preferredRole = role },
                                    label = { Text(role.displayName, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent.copy(alpha = 0.2f),
                                        selectedLabelColor = accent,
                                        containerColor = SlateElevated,
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = HairlineBorder,
                                        selectedBorderColor = accent.copy(alpha = 0.6f)
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = { onSaveProfile(displayName, bio, preferredRole) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                            modifier = Modifier.fillMaxWidth().testTag("profile_save_button")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save Profile to Cloud")
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().testTag("profile_signout_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", color = CrimsonAlert)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
