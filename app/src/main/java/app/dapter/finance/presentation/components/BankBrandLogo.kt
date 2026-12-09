package app.dapter.finance.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.R
import app.dapter.finance.domain.model.BankBrand

@DrawableRes
fun bankBrandLogoRes(brand: BankBrand): Int? = when (brand) {
    BankBrand.KASPI -> R.drawable.ic_bank_kaspi
    BankBrand.HALYK -> R.drawable.ic_bank_halyk
    BankBrand.FREEDOM -> R.drawable.ic_bank_freedom
    BankBrand.FORTE -> R.drawable.ic_bank_forte
    BankBrand.BEREKE -> R.drawable.ic_bank_bereke
    BankBrand.BCC -> R.drawable.ic_bank_bcc
    BankBrand.JUSAN -> R.drawable.ic_bank_jusan
    BankBrand.EUBANK -> R.drawable.ic_bank_eubank
    BankBrand.HCB -> R.drawable.ic_bank_hcb
    BankBrand.SIMPLY -> R.drawable.ic_bank_simply
    BankBrand.CASH -> R.drawable.ic_bank_cash
    BankBrand.OTHER -> null
}

@Composable
fun BankBrandLogo(
    bankBrand: BankBrand,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val resId = bankBrandLogoRes(bankBrand)
    if (resId != null) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = bankBrand.displayName,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalance,
                contentDescription = bankBrand.displayName,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}
