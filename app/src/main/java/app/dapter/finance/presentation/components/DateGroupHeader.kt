package app.dapter.finance.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Formats a date relative to today/yesterday or as full day string matching Image 2 mockup.
 * E.g. "Today, Oct 15", "Yesterday", "15 October 2026".
 */
fun formatRelativeDateTitle(
    firstDate: Date,
    dayKey: String,
    todayKey: String,
    yesterdayKey: String,
    strings: AppStrings
): String {
    return when (dayKey) {
        todayKey -> {
            val monthFormat = SimpleDateFormat("MMM d", Locale.getDefault())
            "${strings.today}, ${monthFormat.format(firstDate)}"
        }
        yesterdayKey -> {
            strings.yesterday
        }
        else -> {
            val cal = Calendar.getInstance().apply { time = firstDate }
            val calNow = Calendar.getInstance()
            val formatPattern = if (cal.get(Calendar.YEAR) == calNow.get(Calendar.YEAR)) {
                "d MMMM"
            } else {
                "d MMMM yyyy"
            }
            val formatter = SimpleDateFormat(formatPattern, Locale.getDefault())
            formatter.format(firstDate)
        }
    }
}

/**
 * Date Group Header matching Image 2 mockup:
 * - Relative day title (e.g. "Today, Oct 15", "Yesterday", "15 October 2026")
 * - Right-aligned daily net balance pill (+ / - amount in KZT)
 * - Semantic testTag: date_group_header_${dateString}
 */
@Composable
fun DateGroupHeader(
    dateTitle: String,
    netBalance: Double,
    dayKey: String = dateTitle,
    modifier: Modifier = Modifier
) {
    val absNet = kotlin.math.abs(netBalance)
    val formattedNet = formatKzt(absNet)

    val (netPillText, pillContainerColor, pillTextColor) = when {
        netBalance > 0.005 -> Triple(
            "+$formattedNet",
            MaterialTheme.mintBadgeColor,
            MaterialTheme.onMintBadgeColor
        )
        netBalance < -0.005 -> Triple(
            "-$formattedNet",
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        else -> Triple(
            "0 ₸",
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("date_group_header_$dayKey")
            .padding(top = 16.dp, bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    fontFamily = GoogleSansFlexFontFamily
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("date_group_header_$dateTitle")
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = pillContainerColor
            ) {
                Text(
                    text = netPillText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        fontFamily = GoogleSansFlexFontFamily
                    ),
                    color = pillTextColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
            thickness = 0.8.dp
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Date Header - Light", showBackground = true)
@androidx.compose.ui.tooling.preview.Preview(
    name = "Date Header - Dark",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    showBackground = true
)
@Composable
private fun DateGroupHeaderPreview() {
    DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateGroupHeader(dateTitle = "Today, Nov 11", netBalance = 24500.0)
                DateGroupHeader(dateTitle = "Yesterday", netBalance = -18200.0)
            }
        }
    }
}
