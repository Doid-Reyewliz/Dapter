package app.dapter.finance.presentation.settings

import androidx.compose.runtime.Composable
import app.dapter.finance.presentation.viewmodel.NavTab

/**
 * Settings slot owned by the Banking & Parsing subagent.
 * Scope: SMS fallback toggle + permission request, entry to Regex Sandbox (NavTab.PARSER_RULES), notification actions info.
 * STUB created by TeamLead and already rendered inside SettingsScreen's LazyColumn (as one item).
 * Keep this exact signature. Render a section header + BentoCard(s) consistent with SettingsScreen style.
 */
@Composable
fun BankingSettingsSection(onNavigateTab: (NavTab) -> Unit) {
}
