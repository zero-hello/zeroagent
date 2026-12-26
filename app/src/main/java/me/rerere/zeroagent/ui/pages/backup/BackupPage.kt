package me.rerere.zeroagent.ui.pages.backup

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import me.rerere.zeroagent.ui.mochi.ChoiceSegments


import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.pages.backup.components.BackupDialog
import me.rerere.zeroagent.ui.pages.backup.tabs.ImportExportTab
import me.rerere.zeroagent.ui.pages.backup.tabs.ReminderTab
import me.rerere.zeroagent.ui.pages.backup.tabs.S3Tab
import me.rerere.zeroagent.ui.pages.backup.tabs.WebDavTab
import me.rerere.zeroagent.ui.theme.CustomColors
import org.koin.androidx.compose.koinViewModel

@Composable
fun BackupPage(vm: BackupVM = koinViewModel()) {
    val pagerState = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()
    var showRestartDialog by remember { mutableStateOf(false) }


    Scaffold(
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.backup_page_title),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = {
                    BackButton()
                },
            )
        },

        containerColor = CustomColors.topBarColors.containerColor
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            ChoiceSegments(
                items = listOf(
                    0 to stringResource(R.string.backup_page_import_export),
                    1 to stringResource(R.string.backup_page_webdav_backup),
                    2 to stringResource(R.string.backup_page_s3_backup),
                    3 to stringResource(R.string.backup_page_reminder),
                ),
                selected = pagerState.currentPage,
                onSelected = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                when (page) {
                    0 -> {
                        ImportExportTab(
                            vm = vm,
                            onShowRestartDialog = { showRestartDialog = true }
                        )
                    }

                    1 -> {
                        WebDavTab(
                            vm = vm,
                            onShowRestartDialog = { showRestartDialog = true }
                        )
                    }

                    2 -> {
                        S3Tab(
                            vm = vm,
                            onShowRestartDialog = { showRestartDialog = true }
                        )
                    }

                    3 -> {
                        ReminderTab(vm = vm)
                    }
                }
            }
        }
    }

    if (showRestartDialog) {
        BackupDialog()
    }
}
