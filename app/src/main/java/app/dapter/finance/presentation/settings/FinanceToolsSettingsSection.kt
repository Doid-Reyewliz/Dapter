package app.dapter.finance.presentation.settings

import androidx.compose.runtime.Composable
import app.dapter.finance.presentation.viewmodel.NavTab

/**
 * Settings slot owned by the Finance Mechanics subagent.
 * Scope: Entry to Debt tracker (NavTab.DEBTS), PDF report export, anomaly alerts toggle, subscription detector.
 * STUB created by TeamLead and already rendered inside SettingsScreen's LazyColumn (as one item).
 * Keep this exact signature. Render a section header + BentoCard(s) consistent with SettingsScreen style.
 */
@Composable
fun FinanceToolsSettingsSection(onNavigateTab: (NavTab) -> Unit) {
}
