package jp.local.okozukai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import jp.local.okozukai.R

private val ledgerLight = lightColorScheme(
    primary = Color(0xFF296047),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF0F7F2),
    onPrimaryContainer = Color(0xFF202B27),
    background = Color.White,
    onBackground = Color(0xFF202B27),
    surface = Color.White,
    onSurface = Color(0xFF202B27),
    onSurfaceVariant = Color(0xFF53635C),
    outline = Color(0xFF6C8075),
    outlineVariant = Color(0xFFC9D9CF),
    error = Color(0xFFB4233A),
)

private val ledgerDark = darkColorScheme(
    primary = Color(0xFF9CD1B1),
    onPrimary = Color(0xFF143826),
    primaryContainer = Color(0xFF233D31),
    onPrimaryContainer = Color(0xFFE5EDE8),
    background = Color(0xFF151C18),
    onBackground = Color(0xFFE5EDE8),
    surface = Color(0xFF19221D),
    onSurface = Color(0xFFE5EDE8),
    onSurfaceVariant = Color(0xFFB5C5BC),
    outline = Color(0xFF93A79C),
    outlineVariant = Color(0xFF465B50),
    error = Color(0xFFFFB1B9),
)

@Composable
internal fun LedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) ledgerDark else ledgerLight, content = content)
}

@Composable
internal fun entryColor(kind: String): Color = when {
    kind != "INCOME" -> MaterialTheme.colorScheme.error
    isSystemInDarkTheme() -> Color(0xFFABC7FF)
    else -> Color(0xFF2458A1)
}

@Composable
internal fun LedgerPanel(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (highlighted) colors.primaryContainer else colors.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

private val navigationItems = listOf(
    "履歴" to R.drawable.ic_nav_history,
    "集計" to R.drawable.ic_nav_summary,
    "予算" to R.drawable.ic_nav_budget,
    "目標" to R.drawable.ic_nav_goal,
)

@Composable
internal fun LedgerNavigation(current: String, enabled: Boolean, select: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Column {
            HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets)
                    .selectableGroup(),
            ) {
                for ((name, icon) in navigationItems) {
                    val selected = current == name
                    val color = if (selected) colors.primary else colors.onSurfaceVariant
                    Box(
                        Modifier.weight(1f).heightIn(min = 56.dp)
                            .selectable(selected, enabled = enabled, role = Role.Tab) { select(name) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Box(
                                Modifier.align(Alignment.TopCenter).fillMaxWidth(.78f)
                                    .height(2.dp).background(color),
                            )
                        }
                        Column(
                            Modifier.padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = color)
                            Text(name, style = MaterialTheme.typography.labelMedium, color = color)
                        }
                    }
                }
            }
        }
    }
}
