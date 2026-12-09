/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_back
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.auth_sekai_pass_badge
import twilight_light.shared.generated.resources.density_compact
import twilight_light.shared.generated.resources.density_cozy
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.settings_auto_load_history
import twilight_light.shared.generated.resources.settings_auto_space_cjk
import twilight_light.shared.generated.resources.settings_desktop_custom_titlebar
import twilight_light.shared.generated.resources.settings_dev_mode
import twilight_light.shared.generated.resources.settings_export_section
import twilight_light.shared.generated.resources.settings_fold_long_messages
import twilight_light.shared.generated.resources.settings_group_communication
import twilight_light.shared.generated.resources.settings_group_personal
import twilight_light.shared.generated.resources.settings_group_platform
import twilight_light.shared.generated.resources.settings_language_section
import twilight_light.shared.generated.resources.settings_member_list_style_title
import twilight_light.shared.generated.resources.settings_nako_section
import twilight_light.shared.generated.resources.settings_proxy_section
import twilight_light.shared.generated.resources.settings_reduce_motion_title
import twilight_light.shared.generated.resources.settings_remember_reading_pos
import twilight_light.shared.generated.resources.settings_reset_defaults
import twilight_light.shared.generated.resources.settings_room_visibility_section
import twilight_light.shared.generated.resources.settings_runtime_logs
import twilight_light.shared.generated.resources.settings_search_empty
import twilight_light.shared.generated.resources.settings_search_placeholder
import twilight_light.shared.generated.resources.settings_send_shortcut_section
import twilight_light.shared.generated.resources.settings_servers_section
import twilight_light.shared.generated.resources.settings_servers_summary
import twilight_light.shared.generated.resources.settings_summary_advanced
import twilight_light.shared.generated.resources.settings_summary_cached_messages
import twilight_light.shared.generated.resources.settings_summary_dnd_active
import twilight_light.shared.generated.resources.settings_summary_voice_muted
import twilight_light.shared.generated.resources.settings_summary_voice_volume
import twilight_light.shared.generated.resources.settings_swipe_to_reply
import twilight_light.shared.generated.resources.settings_tab_advanced_about
import twilight_light.shared.generated.resources.settings_tab_appearance_display
import twilight_light.shared.generated.resources.settings_tab_chat_input
import twilight_light.shared.generated.resources.settings_tab_connection_storage
import twilight_light.shared.generated.resources.settings_tab_my_account
import twilight_light.shared.generated.resources.settings_tab_notifications_presence
import twilight_light.shared.generated.resources.settings_tab_voice_audio
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.storage_local_cache_section
import twilight_light.shared.generated.resources.theme_amoled_title
import twilight_light.shared.generated.resources.theme_ash
import twilight_light.shared.generated.resources.theme_custom_seed
import twilight_light.shared.generated.resources.theme_mode_dark
import twilight_light.shared.generated.resources.theme_mode_light
import twilight_light.shared.generated.resources.theme_mode_section_title
import twilight_light.shared.generated.resources.theme_mode_system
import twilight_light.shared.generated.resources.theme_monet_dynamic
import twilight_light.shared.generated.resources.theme_nightcord_indigo
import twilight_light.shared.generated.resources.theme_nightcord_plum
import twilight_light.shared.generated.resources.theme_onyx
import twilight_light.shared.generated.resources.theme_twilight
import twilight_light.shared.generated.resources.voice_input_device_section
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.PlatformBackHandler
import kotlin.math.roundToInt
import kotlin.time.Clock

/**
 * Adaptive Material Design 3 Expressive Settings shell with instant search,
 * 7 modular categories, Desktop two-pane workspace, and Mobile collapsible LargeTopAppBar navigation.
 */
@Composable
fun SettingsScreen(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    var searchQuery by remember { mutableStateOf("") }
    val searchCatalog = rememberSettingsSearchCatalog()
    val searchHits = remember(searchCatalog, searchQuery) {
        SettingsSearchIndex.filter(searchCatalog, searchQuery)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.frameBg),
    ) {
        val useCompactLayout = maxWidth < 760.dp
        if (useCompactLayout) {
            MobileExpressiveSettings(
                state = state,
                store = store,
                platformInfo = platformInfo,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchHits = searchHits,
                onClose = onClose,
            )
        } else {
            DesktopExpressiveSettings(
                state = state,
                store = store,
                platformInfo = platformInfo,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchHits = searchHits,
                onClose = onClose,
            )
        }
    }
}

@Composable
private fun DesktopExpressiveSettings(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchHits: List<SettingsSearchEntry>,
    onClose: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left MD3 Expressive category list + search rail
        Column(
            modifier = Modifier
                .width(308.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.nav_settings),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                ExpressiveCircleIconButton(
                    icon = TwilightIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    onClick = onClose,
                )
            }

            SettingsSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
            )

            SettingsCategoryListGroups(
                state = state,
                showSelectionHighlight = searchQuery.isBlank(),
                showChevrons = false,
                onSelectCategory = { tab ->
                    onSearchQueryChange("")
                    store.selectSettingsTab(tab)
                },
            )
        }

        // Right rounded M3 surface pane for live search results or active category detail
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(28.dp),
            color = colors.chatBg,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val activeTitle = if (searchQuery.isNotBlank()) {
                    stringResource(Res.string.settings_search_placeholder)
                } else {
                    settingsTabTitle(state.settingsTab)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = activeTitle,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    ExpressiveCircleIconButton(
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        onClick = onClose,
                        containerColor = expressiveCardColor(colors),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp)
                        .padding(bottom = 32.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        if (searchQuery.isNotBlank()) {
                            SettingsSearchResultsList(
                                hits = searchHits,
                                onSelectHit = { hit ->
                                    onSearchQueryChange("")
                                    store.selectSettingsTab(hit.tab)
                                },
                            )
                        } else {
                            AnimatedContent(
                                targetState = state.settingsTab,
                                transitionSpec = {
                                    if (reduceMotion) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                                    }
                                },
                            ) { tab ->
                                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                    SettingsTabContent(
                                        tab = tab,
                                        state = state,
                                        store = store,
                                        platformInfo = platformInfo,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileExpressiveSettings(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchHits: List<SettingsSearchEntry>,
    onClose: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val inDetail = state.settingsMobileInDetail

    PlatformBackHandler(enabled = true) {
        when {
            searchQuery.isNotBlank() && !inDetail -> onSearchQueryChange("")
            inDetail -> store.exitSettingsMobileDetail()
            else -> onClose()
        }
    }

    AnimatedContent(
        targetState = inDetail,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else if (targetState) {
                (slideInHorizontally(tween(220)) { it / 3 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 5 } + fadeOut(tween(140)))
            } else {
                (slideInHorizontally(tween(220)) { -it / 3 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(140)))
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { showingDetail ->
        if (!showingDetail) {
            val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                containerColor = colors.frameBg,
                topBar = {
                    LargeTopAppBar(
                        title = {
                            Text(
                                text = stringResource(Res.string.nav_settings),
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 10.dp)) {
                                ExpressiveCircleIconButton(
                                    icon = TwilightIcons.ArrowBack,
                                    contentDescription = stringResource(Res.string.action_back),
                                    onClick = onClose,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.frameBg,
                            scrolledContainerColor = colors.sidebarBg,
                            titleContentColor = colors.textPrimary,
                        ),
                        scrollBehavior = scrollBehavior,
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SettingsSearchField(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                    )

                    if (searchQuery.isNotBlank()) {
                        SettingsSearchResultsList(
                            hits = searchHits,
                            onSelectHit = { hit ->
                                onSearchQueryChange("")
                                store.selectSettingsTab(hit.tab)
                            },
                        )
                    } else {
                        // Account hero card
                        ExpressiveSettingsItem(
                            position = ExpressivePosition.SINGLE,
                            onClick = { store.selectSettingsTab(SettingsTab.MY_ACCOUNT) },
                            horizontalPadding = 16.dp,
                            verticalPadding = 14.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                UserAvatar(
                                    displayName = state.activeDisplayName,
                                    avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                                    size = 52.dp,
                                    containerColor = if (state.isAuthenticated) colors.accent else colors.elevatedBg,
                                    contentColor = if (state.isAuthenticated) colors.onAccent else colors.textPrimary,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = state.activeDisplayName,
                                        color = colors.textPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (state.isAuthenticated) {
                                            state.currentUser?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                                ?: stringResource(Res.string.auth_sekai_pass_badge)
                                        } else {
                                            stringResource(Res.string.status_guest_mode)
                                        },
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = TwilightIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        SettingsCategoryListGroups(
                            state = state,
                            showSelectionHighlight = false,
                            showChevrons = true,
                            onSelectCategory = store::selectSettingsTab,
                        )
                    }
                }
            }
        } else {
            val detailScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(detailScrollBehavior.nestedScrollConnection),
                containerColor = colors.frameBg,
                topBar = {
                    LargeTopAppBar(
                        title = {
                            Text(
                                text = settingsTabTitle(state.settingsTab),
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 10.dp)) {
                                ExpressiveCircleIconButton(
                                    icon = TwilightIcons.ArrowBack,
                                    contentDescription = stringResource(Res.string.action_back),
                                    onClick = store::exitSettingsMobileDetail,
                                )
                            }
                        },
                        actions = {
                            Box(modifier = Modifier.padding(end = 10.dp)) {
                                ExpressiveCircleIconButton(
                                    icon = TwilightIcons.Close,
                                    contentDescription = stringResource(Res.string.action_close),
                                    onClick = onClose,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.frameBg,
                            scrolledContainerColor = colors.sidebarBg,
                            titleContentColor = colors.textPrimary,
                        ),
                        scrollBehavior = detailScrollBehavior,
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    SettingsTabContent(
                        tab = state.settingsTab,
                        state = state,
                        store = store,
                        platformInfo = platformInfo,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colors = LocalTwilightColors.current
    val textFieldState = rememberTextFieldState(initialText = query)
    LaunchedEffect(query) {
        if (query != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != query) {
                onQueryChange(current)
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(expressiveCardColor(colors))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = TwilightIcons.Search,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            if (textFieldState.text.isEmpty()) {
                Text(
                    text = stringResource(Res.string.settings_search_placeholder),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            BasicTextField(
                state = textFieldState,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (textFieldState.text.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(expressiveControlColor(colors))
                    .handCursor()
                    .clickable {
                        textFieldState.setTextAndPlaceCursorAtEnd("")
                        onQueryChange("")
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = TwilightIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsSearchResultsList(
    hits: List<SettingsSearchEntry>,
    onSelectHit: (SettingsSearchEntry) -> Unit,
) {
    val colors = LocalTwilightColors.current
    if (hits.isEmpty()) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            Text(
                text = stringResource(Res.string.settings_search_empty),
                color = colors.textMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }
    ExpressiveSettingsGroup {
        hits.forEachIndexed { idx, hit ->
            ExpressiveActionRow(
                title = hit.title,
                description = hit.description,
                trailingText = settingsTabTitle(hit.tab),
                position = expressivePositionFor(idx, hits.size),
                onClick = { onSelectHit(hit) },
            )
        }
    }
}

private data class SettingsCategoryDescriptor(
    val tab: SettingsTab,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val badgeColor: Color,
    val iconTint: Color,
)

@Composable
private fun SettingsCategoryListGroups(
    state: TwilightUiState,
    showSelectionHighlight: Boolean,
    showChevrons: Boolean,
    onSelectCategory: (SettingsTab) -> Unit,
) {
    val colors = LocalTwilightColors.current
    val now = Clock.System.now().toEpochMilliseconds()

    val accountSummary = if (state.isAuthenticated) {
        "${state.activeDisplayName} · ${stringResource(Res.string.auth_sekai_pass_badge)}"
    } else {
        "${state.activeDisplayName} · ${stringResource(Res.string.status_guest_mode)}"
    }
    val appearanceSummary = "${themeModeLabel(state.themeMode)} · ${themePresetLabel(state.themePreset)}"
    val chatSummary = when (state.messageDensity) {
        MessageDensity.COZY -> stringResource(Res.string.density_cozy)
        MessageDensity.COMPACT -> stringResource(Res.string.density_compact)
    }
    val alertsSummary = if (state.alertPreferences.isDndActive(now)) {
        stringResource(Res.string.settings_summary_dnd_active)
    } else if (!state.alertPreferences.soundEnabled) {
        stringResource(Res.string.settings_summary_voice_muted)
    } else {
        "${(state.alertPreferences.soundVolume * 100f).roundToInt()}%"
    }
    val voiceSummary = if (state.voice.outputMuted) {
        stringResource(Res.string.settings_summary_voice_muted)
    } else {
        stringResource(Res.string.settings_summary_voice_volume, (state.voice.outputVolume * 100f).roundToInt())
    }
    val connectionSummary = stringResource(
        Res.string.settings_servers_summary,
        state.servers.size,
        stringResource(Res.string.settings_summary_cached_messages, state.cachedMessageCount.toInt()),
    )

    val personalCategories = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.MY_ACCOUNT,
            icon = TwilightIcons.People,
            title = stringResource(Res.string.settings_tab_my_account),
            subtitle = accountSummary,
            badgeColor = colors.accent.copy(alpha = 0.16f),
            iconTint = colors.accent,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.APPEARANCE_DISPLAY,
            icon = TwilightIcons.Palette,
            title = stringResource(Res.string.settings_tab_appearance_display),
            subtitle = appearanceSummary,
            badgeColor = colors.online.copy(alpha = 0.16f),
            iconTint = colors.online,
        ),
    )

    val communicationCategories = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.CHAT_INPUT,
            icon = TwilightIcons.ChatBubble,
            title = stringResource(Res.string.settings_tab_chat_input),
            subtitle = chatSummary,
            badgeColor = colors.idle.copy(alpha = 0.18f),
            iconTint = colors.idle,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.NOTIFICATIONS_PRESENCE,
            icon = TwilightIcons.Notifications,
            title = stringResource(Res.string.settings_tab_notifications_presence),
            subtitle = alertsSummary,
            badgeColor = colors.danger.copy(alpha = 0.16f),
            iconTint = colors.danger,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.VOICE_AUDIO,
            icon = TwilightIcons.VolumeUp,
            title = stringResource(Res.string.settings_tab_voice_audio),
            subtitle = voiceSummary,
            badgeColor = colors.online.copy(alpha = 0.16f),
            iconTint = colors.online,
        ),
    )

    val platformCategories = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.CONNECTION_STORAGE,
            icon = TwilightIcons.Storage,
            title = stringResource(Res.string.settings_tab_connection_storage),
            subtitle = connectionSummary,
            badgeColor = colors.accent.copy(alpha = 0.16f),
            iconTint = colors.accent,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.ADVANCED_ABOUT,
            icon = TwilightIcons.Settings,
            title = stringResource(Res.string.settings_tab_advanced_about),
            subtitle = stringResource(Res.string.settings_summary_advanced),
            badgeColor = colors.textSecondary.copy(alpha = 0.16f),
            iconTint = colors.textSecondary,
        ),
    )

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_personal)) {
        personalCategories.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, personalCategories.size),
                selected = showSelectionHighlight && state.settingsTab == item.tab,
                showChevron = showChevrons,
                iconBadgeColor = item.badgeColor,
                iconTint = item.iconTint,
                onClick = { onSelectCategory(item.tab) },
            )
        }
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_communication)) {
        communicationCategories.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, communicationCategories.size),
                selected = showSelectionHighlight && state.settingsTab == item.tab,
                showChevron = showChevrons,
                iconBadgeColor = item.badgeColor,
                iconTint = item.iconTint,
                onClick = { onSelectCategory(item.tab) },
            )
        }
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_platform)) {
        platformCategories.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, platformCategories.size),
                selected = showSelectionHighlight && state.settingsTab == item.tab,
                showChevron = showChevrons,
                iconBadgeColor = item.badgeColor,
                iconTint = item.iconTint,
                onClick = { onSelectCategory(item.tab) },
            )
        }
    }
}

@Composable
private fun rememberSettingsSearchCatalog(): List<SettingsSearchEntry> {
    val entries = listOf(
        SettingsSearchEntry(
            id = "account-visibility",
            tab = SettingsTab.MY_ACCOUNT,
            title = stringResource(Res.string.settings_room_visibility_section),
            description = stringResource(Res.string.settings_tab_my_account),
            keywords = listOf("visibility", "online", "offline", "hidden", "状态", "隐身", "离线", "账号"),
        ),
        SettingsSearchEntry(
            id = "theme-mode",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.theme_mode_section_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("theme", "dark", "light", "system", "monet", "color", "主题", "明暗", "配色", "靛蓝", "梅紫"),
        ),
        SettingsSearchEntry(
            id = "amoled",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.theme_amoled_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("amoled", "black", "oled", "纯黑"),
        ),
        SettingsSearchEntry(
            id = "member-style",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.settings_member_list_style_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("member", "cards", "classic", "成员", "卡片"),
        ),
        SettingsSearchEntry(
            id = "reduce-motion",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.settings_reduce_motion_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("motion", "animation", "font", "scale", "动画", "字号", "缩放"),
        ),
        SettingsSearchEntry(
            id = "language",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.settings_language_section),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("language", "locale", "english", "chinese", "语言", "中文"),
        ),
        SettingsSearchEntry(
            id = "chat-fold",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_fold_long_messages),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("fold", "code", "spoiler", "折叠", "代码", "剧透"),
        ),
        SettingsSearchEntry(
            id = "chat-cjk-space",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_auto_space_cjk),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("pangu", "space", "cjk", "空格", "混排"),
        ),
        SettingsSearchEntry(
            id = "chat-history",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_auto_load_history),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("history", "scroll", "pagination", "历史", "加载"),
        ),
        SettingsSearchEntry(
            id = "chat-reading-pos",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_remember_reading_pos),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("reading", "anchor", "unread", "阅读位置", "未读"),
        ),
        SettingsSearchEntry(
            id = "chat-gestures",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_swipe_to_reply),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("swipe", "double", "tap", "gesture", "左滑", "双击", "手势"),
        ),
        SettingsSearchEntry(
            id = "chat-shortcut",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_send_shortcut_section),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("enter", "ctrl", "shortcut", "send", "快捷键", "回车"),
        ),
        SettingsSearchEntry(
            id = "chat-nako",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_nako_section),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("nako", "ai", "stream", "clear", "上下文", "流式"),
        ),
        SettingsSearchEntry(
            id = "alerts",
            tab = SettingsTab.NOTIFICATIONS_PRESENCE,
            title = stringResource(Res.string.settings_tab_notifications_presence),
            description = stringResource(Res.string.settings_group_communication),
            keywords = listOf("dnd", "sound", "volume", "mention", "reply", "follow", "通知", "免打扰", "音效", "关注"),
        ),
        SettingsSearchEntry(
            id = "voice",
            tab = SettingsTab.VOICE_AUDIO,
            title = stringResource(Res.string.voice_input_device_section),
            description = stringResource(Res.string.settings_tab_voice_audio),
            keywords = listOf("voice", "mic", "audio", "aec", "noise", "agc", "麦克风", "语音", "降噪", "音量"),
        ),
        SettingsSearchEntry(
            id = "servers",
            tab = SettingsTab.CONNECTION_STORAGE,
            title = stringResource(Res.string.settings_servers_section),
            description = stringResource(Res.string.settings_tab_connection_storage),
            keywords = listOf("server", "instance", "url", "custom", "服务器", "实例"),
        ),
        SettingsSearchEntry(
            id = "storage",
            tab = SettingsTab.CONNECTION_STORAGE,
            title = stringResource(Res.string.storage_local_cache_section),
            description = stringResource(Res.string.settings_tab_connection_storage),
            keywords = listOf("cache", "sqlite", "clear", "storage", "缓存", "清理", "存储"),
        ),
        SettingsSearchEntry(
            id = "proxy",
            tab = SettingsTab.CONNECTION_STORAGE,
            title = stringResource(Res.string.settings_proxy_section),
            description = stringResource(Res.string.settings_tab_connection_storage),
            keywords = listOf("proxy", "http", "socks5", "network", "代理", "网络"),
        ),
        SettingsSearchEntry(
            id = "export",
            tab = SettingsTab.CONNECTION_STORAGE,
            title = stringResource(Res.string.settings_export_section),
            description = stringResource(Res.string.settings_tab_connection_storage),
            keywords = listOf("export", "markdown", "json", "history", "导出", "记录"),
        ),
        SettingsSearchEntry(
            id = "dev-mode",
            tab = SettingsTab.ADVANCED_ABOUT,
            title = stringResource(Res.string.settings_dev_mode),
            description = stringResource(Res.string.settings_tab_advanced_about),
            keywords = listOf("developer", "id", "copy", "debug", "开发者", "复制"),
        ),
        SettingsSearchEntry(
            id = "runtime-logs",
            tab = SettingsTab.ADVANCED_ABOUT,
            title = stringResource(Res.string.settings_runtime_logs),
            description = stringResource(Res.string.settings_tab_advanced_about),
            keywords = listOf("log", "diagnostics", "error", "日志", "诊断"),
        ),
        SettingsSearchEntry(
            id = "desktop-window",
            tab = SettingsTab.ADVANCED_ABOUT,
            title = stringResource(Res.string.settings_desktop_custom_titlebar),
            description = stringResource(Res.string.settings_tab_advanced_about),
            keywords = listOf("window", "titlebar", "frameless", "tray", "桌面", "无边框", "托盘"),
        ),
        SettingsSearchEntry(
            id = "reset-defaults",
            tab = SettingsTab.ADVANCED_ABOUT,
            title = stringResource(Res.string.settings_reset_defaults),
            description = stringResource(Res.string.settings_tab_advanced_about),
            keywords = listOf("reset", "default", "about", "license", "重置", "关于", "许可"),
        ),
    )
    return entries
}

@Composable
private fun settingsTabTitle(tab: SettingsTab): String = when (tab) {
    SettingsTab.MY_ACCOUNT -> stringResource(Res.string.settings_tab_my_account)
    SettingsTab.APPEARANCE_DISPLAY -> stringResource(Res.string.settings_tab_appearance_display)
    SettingsTab.CHAT_INPUT -> stringResource(Res.string.settings_tab_chat_input)
    SettingsTab.NOTIFICATIONS_PRESENCE -> stringResource(Res.string.settings_tab_notifications_presence)
    SettingsTab.VOICE_AUDIO -> stringResource(Res.string.settings_tab_voice_audio)
    SettingsTab.CONNECTION_STORAGE -> stringResource(Res.string.settings_tab_connection_storage)
    SettingsTab.ADVANCED_ABOUT -> stringResource(Res.string.settings_tab_advanced_about)
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(Res.string.theme_mode_system)
    ThemeMode.LIGHT -> stringResource(Res.string.theme_mode_light)
    ThemeMode.DARK -> stringResource(Res.string.theme_mode_dark)
}

@Composable
private fun themePresetLabel(preset: ThemePreset): String = when (preset) {
    ThemePreset.TWILIGHT_DARK, ThemePreset.LIGHT, ThemePreset.PURE_BLACK -> stringResource(Res.string.theme_twilight)
    ThemePreset.NIGHTCORD_INDIGO -> stringResource(Res.string.theme_nightcord_indigo)
    ThemePreset.NIGHTCORD_PLUM -> stringResource(Res.string.theme_nightcord_plum)
    ThemePreset.ASH -> stringResource(Res.string.theme_ash)
    ThemePreset.ONYX -> stringResource(Res.string.theme_onyx)
    ThemePreset.MONET_DYNAMIC -> stringResource(Res.string.theme_monet_dynamic)
    ThemePreset.CUSTOM_SEED -> stringResource(Res.string.theme_custom_seed)
}

@Composable
private fun SettingsTabContent(
    tab: SettingsTab,
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
) {
    when (tab) {
        SettingsTab.MY_ACCOUNT -> AccountPrivacySettingsContent(state = state, store = store)
        SettingsTab.APPEARANCE_DISPLAY -> AppearanceSettingsContent(state = state, store = store)
        SettingsTab.CHAT_INPUT -> ChatInputSettingsContent(state = state, store = store)
        SettingsTab.NOTIFICATIONS_PRESENCE -> NotificationsSettingsContent(state = state, store = store)
        SettingsTab.VOICE_AUDIO -> VoiceAudioSettingsContent(state = state, store = store)
        SettingsTab.CONNECTION_STORAGE -> ConnectionStorageSettingsContent(state = state, store = store)
        SettingsTab.ADVANCED_ABOUT -> AdvancedAboutSettingsContent(
            state = state,
            store = store,
            platformInfo = platformInfo,
        )
    }
}
