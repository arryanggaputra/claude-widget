package co.swipey.claudewidget.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import co.swipey.claudewidget.data.UsageRepository
import co.swipey.claudewidget.data.models.UsagePeriod
import co.swipey.claudewidget.data.models.UsageSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    usageRepository: UsageRepository,
    onLogout: () -> Unit
) {
    val vm: DashboardViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return DashboardViewModel(usageRepository) as T
            }
        }
    )
    val state by vm.state.collectAsState()
    val period by vm.period.collectAsState()
    var showMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Claude Usage") },
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Refresh") },
                            onClick = { showMenu = false; vm.refresh() }
                        )
                        DropdownMenuItem(
                            text = { Text("Logout") },
                            onClick = { showMenu = false; onLogout() }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PeriodTabs(selected = period, onSelect = vm::selectPeriod)
            Spacer(modifier = Modifier.height(16.dp))

            when (val s = state) {
                is DashboardState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is DashboardState.Success -> UsageSummaryCard(
                    summary = s.summary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                is DashboardState.Error -> ErrorCard(
                    message = s.message,
                    isScope = s.isScope,
                    onRetry = vm::refresh,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun PeriodTabs(selected: UsagePeriod, onSelect: (UsagePeriod) -> Unit) {
    TabRow(selectedTabIndex = selected.ordinal) {
        UsagePeriod.values().forEach { p ->
            Tab(
                selected = selected == p,
                onClick = { onSelect(p) },
                text = {
                    Text(when (p) {
                        UsagePeriod.TODAY -> "Today"
                        UsagePeriod.WEEK -> "7 Days"
                        UsagePeriod.MONTH -> "30 Days"
                    })
                }
            )
        }
    }
}

@Composable
private fun UsageSummaryCard(summary: UsageSummary, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatRow("Input tokens", formatTokens(summary.inputTokens))
            StatRow("Output tokens", formatTokens(summary.outputTokens))
            HorizontalDivider()
            StatRow("Total tokens", formatTokens(summary.totalTokens), bold = true)
            StatRow("Estimated cost", formatCost(summary.costUsd), bold = true)
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun ErrorCard(
    message: String,
    isScope: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (isScope) "Insufficient API key scope" else "Error",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (isScope) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Go to console.anthropic.com → API Keys → enable Usage data access",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

private fun formatTokens(count: Long): String = when {
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}

private fun formatCost(costUsd: Double): String =
    if (costUsd < 0.01) "$%.4f".format(costUsd) else "$%.2f".format(costUsd)
