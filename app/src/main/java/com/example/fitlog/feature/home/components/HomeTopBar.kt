package com.example.fitlog.feature.home.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogTopBar

@Composable
fun HomeTopBar(
    onOpenCalendar: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FitLogTopBar(
        title = "",
        modifier = modifier,
        navigationIcon = {
            FitLogFloatingIconButton(onClick = onOpenCalendar) {
                Icon(
                    painter = painterResource(R.drawable.calendar_today_24px),
                    contentDescription = stringResource(R.string.home_cd_calendar),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        actions = {
            FitLogFloatingIconButton(onClick = onOpenSearch) {
                Icon(
                    painter = painterResource(R.drawable.search_24px),
                    contentDescription = stringResource(R.string.home_cd_search),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    )
}
