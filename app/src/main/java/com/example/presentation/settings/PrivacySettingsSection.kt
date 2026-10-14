package com.example.presentation.settings

import androidx.compose.runtime.Composable
import com.example.presentation.viewmodel.NavTab

/**
 * Settings slot owned by the Privacy & Hardening subagent.
 * Scope: FLAG_SECURE (screenshot/recents protection) toggle, hide-balance toggle, DB encryption status.
 * STUB created by TeamLead and already rendered inside SettingsScreen's LazyColumn (as one item).
 * Keep this exact signature. Render a section header + BentoCard(s) consistent with SettingsScreen style.
 */
@Composable
fun PrivacySettingsSection(onNavigateTab: (NavTab) -> Unit) {
}
