package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.ui.LocalAdminWaiting
import com.artiuillab.tieryourlife.core.theme.ui.OnResumeEffect

/** Around the whole app: what waits for staff, asked on opening and coming back, for every badge under it. */
@Composable
fun ProvideAdminWaiting(content: @Composable () -> Unit) {
    val viewModel: AdminCountsViewModel = hiltViewModel()
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    OnResumeEffect(onResume = viewModel::onResume)
    CompositionLocalProvider(LocalAdminWaiting provides (counts?.total ?: 0), content = content)
}
