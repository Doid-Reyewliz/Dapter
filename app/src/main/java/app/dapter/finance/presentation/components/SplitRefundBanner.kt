package app.dapter.finance.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.heuristics.SplitRefundCandidate
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.tabularMoney
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SplitRefundBanner(
    candidate: SplitRefundCandidate,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val lang = strings.language
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag(lang.code))
    val totalRefundStr = formatter.format(candidate.totalRefund)
    val originalAmountStr = formatter.format(candidate.parentExpense.amount)
    val adjustedAmountStr = formatter.format(candidate.adjustedExpenseAmount)
    val currency = candidate.parentExpense.currency

    val bannerTitle = when (lang) {
        AppLanguage.KAZAKH -> "Ортақ шотты біріктіру"
        AppLanguage.RUSSIAN -> "Авто-склейка складчины"
        AppLanguage.ENGLISH -> "Merge split bill"
    }
    val bannerBody = when (lang) {
        AppLanguage.KAZAKH -> "$totalRefundStr $currency сомасына ${candidate.transferCount} аударым — ортақ шот қайтарымы сияқты. Шығынды нақты $adjustedAmountStr $currency дейін азайту керек пе?"
        AppLanguage.RUSSIAN -> "Похоже, ${candidate.transferCount} перевода на $totalRefundStr $currency — это возврат за счёт. Схлопнуть расход до реальных $adjustedAmountStr $currency?"
        AppLanguage.ENGLISH -> "Looks like ${candidate.transferCount} transfers totaling $totalRefundStr $currency are split reimbursements. Adjust expense to $adjustedAmountStr $currency?"
    }
    val acceptLabel = when (lang) {
        AppLanguage.KAZAKH -> "Шығынға есептеу ($adjustedAmountStr $currency)"
        AppLanguage.RUSSIAN -> "Зачесть в расход ($adjustedAmountStr $currency)"
        AppLanguage.ENGLISH -> "Apply ($adjustedAmountStr $currency)"
    }
    val dismissCd = when (lang) {
        AppLanguage.KAZAKH -> "Жабу"
        AppLanguage.RUSSIAN -> "Скрыть"
        AppLanguage.ENGLISH -> "Dismiss"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = CardShape,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = bannerTitle,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = bannerTitle,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${candidate.parentExpense.merchant} • $originalAmountStr $currency",
                            style = MaterialTheme.typography.bodySmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = dismissCd,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = bannerBody,
                style = MaterialTheme.typography.bodyMedium.tabularMoney(),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = {
                        tactile.onSuccess()
                        onAccept()
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = ButtonDefaults.ContentPadding,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(
                        text = acceptLabel,
                        style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney()
                    )
                }
            }
        }
    }
}
