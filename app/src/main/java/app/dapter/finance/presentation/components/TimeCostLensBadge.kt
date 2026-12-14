package app.dapter.finance.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.TimeCostConverter
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.tabularMoney

@Composable
fun TimeCostLensBadge(
    amount: Double,
    profile: UserProfile,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onTertiaryContainer
) {
    val lifeHoursStr = TimeCostConverter.formatLifeHours(amount, profile) ?: return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(ChipShape)
            .background(backgroundColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Icon(
            imageVector = Icons.Default.HourglassTop,
            contentDescription = "Часы жизни",
            tint = contentColor,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = lifeHoursStr,
            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
            color = contentColor
        )
    }
}
