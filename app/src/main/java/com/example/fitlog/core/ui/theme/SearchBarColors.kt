@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.fitlog.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun searchBarColors(
    containerColor: Color = FitLogTokens.colors.searchField,
) = SearchBarDefaults.colors(
    containerColor = containerColor,
    dividerColor = MaterialTheme.colorScheme.outlineVariant,
    inputFieldColors = searchInputFieldColors(),
)

@Composable
fun searchInputFieldColors() = SearchBarDefaults.inputFieldColors(
    focusedContainerColor = FitLogTokens.colors.searchField,
    unfocusedContainerColor = FitLogTokens.colors.searchField,
    disabledContainerColor = FitLogTokens.colors.searchField,
)
