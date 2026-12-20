package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.CoachDiagnosis
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.fitLogIridescentGlow
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.analysis.formatCoachDiagnosis

@Composable
fun CoachDiagnosisCard(
    diagnosis: CoachDiagnosis,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer

    FitLogCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fitLogIridescentGlow()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.auto_awesome_filled_24px),
                    contentDescription = null,
                    tint = onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.analysis_coach_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = onPrimaryContainer,
                )
            }
            Text(
                text = formatCoachDiagnosis(diagnosis),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
            )
        }
    }
}
