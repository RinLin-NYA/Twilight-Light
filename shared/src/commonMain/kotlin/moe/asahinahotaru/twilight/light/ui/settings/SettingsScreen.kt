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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButtonStyle
import moe.asahinahotaru.twilight.light.ui.kit.twilightFadeEnter
import moe.asahinahotaru.twilight.light.ui.kit.twilightFadeExit
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.PlatformBackHandler
import moe.asahinahotaru.twilight.light.ui.theme.SettingsCategoryTone
import moe.asahinahotaru.twilight.light.ui.theme.settingsCanvasColor
import moe.asahinahotaru.twilight.light.ui.theme.settingsCardColor
import moe.asahinahotaru.twilight.light.ui.theme.settingsCategoryColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.about_section_title
import twilight_light.shared.generated.resources.action_back
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.auth_sekai_pass_badge
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.settings_auto_load_history
import twilight_light.shared.generated.resources.settings_auto_space_cjk
import twilight_light.shared.generated.resources.settings_desc_about
import twilight_light.shared.generated.resources.settings_desc_advanced
import twilight_light.shared.generated.resources.settings_desc_advanced_mobile
import twilight_light.shared.generated.resources.settings_desc_appearance_display
import twilight_light.shared.generated.resources.settings_desc_chat_input
import twilight_light.shared.generated.resources.settings_desc_chat_input_mobile
import twilight_light.shared.generated.resources.settings_desc_network_connection
import twilight_light.shared.generated.resources.settings_desc_notifications_presence
import twilight_light.shared.generated.resources.settings_desc_storage
import twilight_light.shared.generated.resources.settings_desc_voice_audio
import twilight_light.shared.generated.resources.settings_desc_voice_audio_mobile
import twilight_light.shared.generated.resources.settings_desktop_custom_titlebar
import twilight_light.shared.generated.resources.settings_dev_mode
import twilight_light.shared.generated.resources.settings_export_section
import twilight_light.shared.generated.resources.settings_fold_long_messages
import twilight_light.shared.generated.resources.settings_group_alerts_voice
import twilight_light.shared.generated.resources.settings_group_experience
import twilight_light.shared.generated.resources.settings_group_network_system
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
import twilight_light.shared.generated.resources.settings_swipe_to_reply
import twilight_light.shared.generated.resources.settings_tab_about
import twilight_light.shared.generated.resources.settings_tab_advanced
import twilight_light.shared.generated.resources.settings_tab_appearance_display
import twilight_light.shared.generated.resources.settings_tab_chat_input
import twilight_light.shared.generated.resources.settings_tab_my_account
import twilight_light.shared.generated.resources.settings_tab_network_connection
import twilight_light.shared.generated.resources.settings_tab_notifications_presence
import twilight_light.shared.generated.resources.settings_tab_storage
import twilight_light.shared.generated.resources.settings_tab_voice_audio
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.storage_local_cache_section
import twilight_light.shared.generated.resources.theme_amoled_title
import twilight_light.shared.generated.resources.theme_mode_section_title
import twilight_light.shared.generated.resources.voice_input_device_section

/**
 * Adaptive Material Design 3 Expressive Settings shell with instant search,
 * top account hero card, split modular categories, Desktop two-pane workspace,
 * and Mobile collapsible LargeTopAppBar navigation.
 */
@Composable
fun SettingsScreen(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    val searchCatalog = rememberSettingsSearchCatalog(isMobile = platformInfo.isMobile)
    val searchHits = remember(searchCatalog, searchQuery) {
        SettingsSearchIndex.filter(searchCatalog, searchQuery)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(settingsCanvasColor()),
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
    val colorScheme = MaterialTheme.colorScheme
    val detailEnter = twilightFadeEnter(fast = true)
    val detailExit = twilightFadeExit(fast = true)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left MD3 Expressive navigation rail: search + account hero card + grouped categories
        Column(
            modifier = Modifier
                .width(308.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(Res.string.nav_settings),
                color = colorScheme.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )

            SettingsSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
            )

            SettingsAccountHeroCard(
                state = state,
                selected = searchQuery.isBlank() && state.settingsTab == SettingsTab.MY_ACCOUNT,
                showChevron = false,
                onClick = {
                    onSearchQueryChange("")
                    store.selectSettingsTab(SettingsTab.MY_ACCOUNT)
                },
            )

            SettingsCategoryListGroups(
                state = state,
                isMobile = platformInfo.isMobile,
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
            shape = MaterialTheme.shapes.extraLarge,
            color = colorScheme.surfaceContainerLow,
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
                        color = colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    TwilightIconButton(
                        onClick = onClose,
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        style = TwilightIconButtonStyle.TONAL,
                        containerColor = settingsCardColor(),
                        tint = colorScheme.onSurface,
                    )
                }

                val desktopDetailScrollState = rememberScrollState()
                LaunchedEffect(state.settingsTab, searchQuery) {
                    desktopDetailScrollState.scrollTo(0)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(desktopDetailScrollState)
                        .padding(horizontal = 28.dp)
                        .padding(bottom = 32.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth(),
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
                                transitionSpec = { detailEnter togetherWith detailExit },
                                label = "settingsDesktopTabContent",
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    val colorScheme = MaterialTheme.colorScheme
    val canvasColor = settingsCanvasColor()
    val cardColor = settingsCardColor()
    val reduceMotion = LocalReduceMotion.current
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fadeInTrans = twilightFadeEnter(fast = true)
    val fadeOutTrans = twilightFadeExit(fast = true)
    val inDetail = state.settingsMobileInDetail
    // Hoisted above AnimatedContent so navigating into a subpage and pressing Back preserves
    // Settings Home's scroll offset and collapsed LargeTopAppBar state.
    val homeScrollState = rememberScrollState()
    val homeScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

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
                fadeInTrans togetherWith fadeOutTrans
            } else if (targetState) {
                (slideInHorizontally(spatialSpec) { it / 3 } + fadeInTrans) togetherWith
                    (slideOutHorizontally(spatialSpec) { -it / 5 } + fadeOutTrans)
            } else {
                (slideInHorizontally(spatialSpec) { -it / 3 } + fadeInTrans) togetherWith
                    (slideOutHorizontally(spatialSpec) { it / 5 } + fadeOutTrans)
            }
        },
        modifier = Modifier.fillMaxSize(),
        label = "settingsMobileNav",
    ) { showingDetail ->
        if (!showingDetail) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(homeScrollBehavior.nestedScrollConnection),
                containerColor = canvasColor,
                topBar = {
                    LargeTopAppBar(
                        title = {
                            Text(
                                text = stringResource(Res.string.nav_settings),
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 6.dp)) {
                                TwilightIconButton(
                                    onClick = onClose,
                                    icon = TwilightIcons.ArrowBack,
                                    contentDescription = stringResource(Res.string.action_back),
                                    style = TwilightIconButtonStyle.TONAL,
                                    containerColor = cardColor,
                                    tint = colorScheme.onSurface,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = canvasColor,
                            scrolledContainerColor = colorScheme.surfaceContainerHigh,
                            titleContentColor = colorScheme.onSurface,
                        ),
                        scrollBehavior = homeScrollBehavior,
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(homeScrollState)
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
                        SettingsAccountHeroCard(
                            state = state,
                            selected = false,
                            showChevron = true,
                            onClick = { store.selectSettingsTab(SettingsTab.MY_ACCOUNT) },
                        )

                        SettingsCategoryListGroups(
                            state = state,
                            isMobile = platformInfo.isMobile,
                            showSelectionHighlight = false,
                            showChevrons = true,
                            onSelectCategory = store::selectSettingsTab,
                        )
                    }
                }
            }
        } else {
            // Keyed per settingsTab so every subpage starts with its own fresh scroll & top bar state.
            key(state.settingsTab) {
                val detailScrollState = rememberScrollState()
                val detailScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(detailScrollBehavior.nestedScrollConnection),
                    containerColor = canvasColor,
                    topBar = {
                        LargeTopAppBar(
                            title = {
                                Text(
                                    text = settingsTabTitle(state.settingsTab),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            navigationIcon = {
                                Box(modifier = Modifier.padding(start = 6.dp)) {
                                    TwilightIconButton(
                                        onClick = store::exitSettingsMobileDetail,
                                        icon = TwilightIcons.ArrowBack,
                                        contentDescription = stringResource(Res.string.action_back),
                                        style = TwilightIconButtonStyle.TONAL,
                                        containerColor = cardColor,
                                        tint = colorScheme.onSurface,
                                    )
                                }
                            },
                            actions = {
                                Box(modifier = Modifier.padding(end = 6.dp)) {
                                    TwilightIconButton(
                                        onClick = onClose,
                                        icon = TwilightIcons.Close,
                                        contentDescription = stringResource(Res.string.action_close),
                                        style = TwilightIconButtonStyle.TONAL,
                                        containerColor = cardColor,
                                        tint = colorScheme.onSurface,
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = canvasColor,
                                scrolledContainerColor = colorScheme.surfaceContainerHigh,
                                titleContentColor = colorScheme.onSurface,
                            ),
                            scrollBehavior = detailScrollBehavior,
                        )
                    },
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(detailScrollState)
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
}

@Composable
private fun SettingsAccountHeroCard(
    state: TwilightUiState,
    selected: Boolean,
    showChevron: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    ExpressiveSettingsItem(
        position = ExpressivePosition.SINGLE,
        selected = selected,
        onClick = onClick,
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
                size = 50.dp,
                containerColor = if (state.isAuthenticated) colorScheme.primary else colorScheme.surfaceContainerHigh,
                contentColor = if (state.isAuthenticated) colorScheme.onPrimary else colorScheme.onSurface,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = state.activeDisplayName,
                    color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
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
                    color = if (selected) {
                        colorScheme.onSecondaryContainer.copy(alpha = 0.82f)
                    } else {
                        colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = TwilightIcons.ChevronRight,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val searchBarState = rememberSearchBarState()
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

    SearchBar(
        state = searchBarState,
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        colors = SearchBarDefaults.colors(containerColor = settingsCardColor()),
        inputField = {
            SearchBarDefaults.InputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = { onQueryChange(it) },
                placeholder = {
                    Text(
                        text = stringResource(Res.string.settings_search_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = TwilightIcons.Search,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                trailingIcon = if (textFieldState.text.isNotEmpty()) {
                    {
                        TwilightIconButton(
                            onClick = {
                                textFieldState.setTextAndPlaceCursorAtEnd("")
                                onQueryChange("")
                            },
                            icon = TwilightIcons.Close,
                            contentDescription = stringResource(Res.string.action_clear),
                            compact = true,
                        )
                    }
                } else {
                    null
                },
            )
        },
    )
}

@Composable
private fun SettingsSearchResultsList(
    hits: List<SettingsSearchEntry>,
    onSelectHit: (SettingsSearchEntry) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    if (hits.isEmpty()) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            Text(
                text = stringResource(Res.string.settings_search_empty),
                color = colorScheme.onSurfaceVariant,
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
    isMobile: Boolean,
    showSelectionHighlight: Boolean,
    showChevrons: Boolean,
    onSelectCategory: (SettingsTab) -> Unit,
) {
    val appearanceColors = settingsCategoryColors(SettingsCategoryTone.APPEARANCE)
    val chatColors = settingsCategoryColors(SettingsCategoryTone.CHAT)
    val notificationsColors = settingsCategoryColors(SettingsCategoryTone.NOTIFICATIONS)
    val voiceColors = settingsCategoryColors(SettingsCategoryTone.VOICE)
    val networkColors = settingsCategoryColors(SettingsCategoryTone.NETWORK)
    val storageColors = settingsCategoryColors(SettingsCategoryTone.STORAGE)
    val advancedColors = settingsCategoryColors(SettingsCategoryTone.ADVANCED)
    val aboutColors = settingsCategoryColors(SettingsCategoryTone.ABOUT)

    val experienceCategories = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.APPEARANCE_DISPLAY,
            icon = TwilightIcons.Palette,
            title = stringResource(Res.string.settings_tab_appearance_display),
            subtitle = stringResource(Res.string.settings_desc_appearance_display),
            badgeColor = appearanceColors.container,
            iconTint = appearanceColors.content,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.CHAT_INPUT,
            icon = TwilightIcons.ChatBubble,
            title = stringResource(Res.string.settings_tab_chat_input),
            subtitle = stringResource(
                if (isMobile) Res.string.settings_desc_chat_input_mobile else Res.string.settings_desc_chat_input,
            ),
            badgeColor = chatColors.container,
            iconTint = chatColors.content,
        ),
    )

    val alertsVoiceCategories = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.NOTIFICATIONS_PRESENCE,
            icon = TwilightIcons.Notifications,
            title = stringResource(Res.string.settings_tab_notifications_presence),
            subtitle = stringResource(Res.string.settings_desc_notifications_presence),
            badgeColor = notificationsColors.container,
            iconTint = notificationsColors.content,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.VOICE_AUDIO,
            icon = TwilightIcons.VolumeUp,
            title = stringResource(Res.string.settings_tab_voice_audio),
            subtitle = stringResource(
                if (isMobile) Res.string.settings_desc_voice_audio_mobile else Res.string.settings_desc_voice_audio,
            ),
            badgeColor = voiceColors.container,
            iconTint = voiceColors.content,
        ),
    )

    val systemCategories = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.NETWORK_CONNECTION,
            icon = TwilightIcons.PublicGlobe,
            title = stringResource(Res.string.settings_tab_network_connection),
            subtitle = stringResource(Res.string.settings_desc_network_connection),
            badgeColor = networkColors.container,
            iconTint = networkColors.content,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.STORAGE_DATA,
            icon = TwilightIcons.Storage,
            title = stringResource(Res.string.settings_tab_storage),
            subtitle = stringResource(Res.string.settings_desc_storage),
            badgeColor = storageColors.container,
            iconTint = storageColors.content,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.ADVANCED,
            icon = TwilightIcons.Settings,
            title = stringResource(Res.string.settings_tab_advanced),
            subtitle = stringResource(
                if (isMobile) Res.string.settings_desc_advanced_mobile else Res.string.settings_desc_advanced,
            ),
            badgeColor = advancedColors.container,
            iconTint = advancedColors.content,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.ABOUT,
            icon = TwilightIcons.Info,
            title = stringResource(Res.string.settings_tab_about),
            subtitle = stringResource(Res.string.settings_desc_about),
            badgeColor = aboutColors.container,
            iconTint = aboutColors.content,
        ),
    )

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_experience)) {
        experienceCategories.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, experienceCategories.size),
                selected = showSelectionHighlight && state.settingsTab == item.tab,
                showChevron = showChevrons,
                iconBadgeColor = item.badgeColor,
                iconTint = item.iconTint,
                onClick = { onSelectCategory(item.tab) },
            )
        }
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_alerts_voice)) {
        alertsVoiceCategories.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, alertsVoiceCategories.size),
                selected = showSelectionHighlight && state.settingsTab == item.tab,
                showChevron = showChevrons,
                iconBadgeColor = item.badgeColor,
                iconTint = item.iconTint,
                onClick = { onSelectCategory(item.tab) },
            )
        }
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_network_system)) {
        systemCategories.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, systemCategories.size),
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
private fun rememberSettingsSearchCatalog(isMobile: Boolean): List<SettingsSearchEntry> = buildList {
    add(
        SettingsSearchEntry(
            id = "account-visibility",
            tab = SettingsTab.MY_ACCOUNT,
            title = stringResource(Res.string.settings_room_visibility_section),
            description = stringResource(Res.string.settings_tab_my_account),
            keywords = listOf("visibility", "online", "offline", "hidden", "状态", "隐身", "离线", "账号"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "theme-mode",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.theme_mode_section_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("theme", "dark", "light", "system", "monet", "color", "主题", "明暗", "配色", "靛蓝", "梅紫"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "amoled",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.theme_amoled_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("amoled", "black", "oled", "纯黑"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "member-style",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.settings_member_list_style_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("member", "cards", "classic", "成员", "卡片"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "reduce-motion",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.settings_reduce_motion_title),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("motion", "animation", "font", "scale", "动画", "字号", "缩放"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "language",
            tab = SettingsTab.APPEARANCE_DISPLAY,
            title = stringResource(Res.string.settings_language_section),
            description = stringResource(Res.string.settings_tab_appearance_display),
            keywords = listOf("language", "locale", "english", "chinese", "语言", "中文"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "chat-fold",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_fold_long_messages),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("fold", "code", "spoiler", "折叠", "代码", "剧透"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "chat-cjk-space",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_auto_space_cjk),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("pangu", "space", "cjk", "空格", "混排"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "chat-history",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_auto_load_history),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("history", "scroll", "pagination", "历史", "加载"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "chat-reading-pos",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_remember_reading_pos),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("reading", "anchor", "unread", "阅读位置", "未读"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "chat-gestures",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_swipe_to_reply),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("swipe", "double", "tap", "gesture", "左滑", "双击", "手势"),
        ),
    )
    if (!isMobile) {
        add(
            SettingsSearchEntry(
                id = "chat-shortcut",
                tab = SettingsTab.CHAT_INPUT,
                title = stringResource(Res.string.settings_send_shortcut_section),
                description = stringResource(Res.string.settings_tab_chat_input),
                keywords = listOf("enter", "ctrl", "shortcut", "send", "快捷键", "回车"),
            ),
        )
    }
    add(
        SettingsSearchEntry(
            id = "chat-nako",
            tab = SettingsTab.CHAT_INPUT,
            title = stringResource(Res.string.settings_nako_section),
            description = stringResource(Res.string.settings_tab_chat_input),
            keywords = listOf("nako", "ai", "stream", "clear", "上下文", "流式"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "alerts",
            tab = SettingsTab.NOTIFICATIONS_PRESENCE,
            title = stringResource(Res.string.settings_tab_notifications_presence),
            description = stringResource(Res.string.settings_group_alerts_voice),
            keywords = listOf("dnd", "sound", "volume", "mention", "reply", "follow", "通知", "免打扰", "音效", "关注"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "voice",
            tab = SettingsTab.VOICE_AUDIO,
            title = stringResource(Res.string.voice_input_device_section),
            description = stringResource(Res.string.settings_tab_voice_audio),
            keywords = listOf("voice", "mic", "audio", "aec", "noise", "agc", "麦克风", "语音", "降噪", "音量"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "servers",
            tab = SettingsTab.NETWORK_CONNECTION,
            title = stringResource(Res.string.settings_servers_section),
            description = stringResource(Res.string.settings_tab_network_connection),
            keywords = listOf("server", "instance", "url", "custom", "服务器", "实例"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "proxy",
            tab = SettingsTab.NETWORK_CONNECTION,
            title = stringResource(Res.string.settings_proxy_section),
            description = stringResource(Res.string.settings_tab_network_connection),
            keywords = listOf("proxy", "http", "socks5", "network", "代理", "网络"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "storage",
            tab = SettingsTab.STORAGE_DATA,
            title = stringResource(Res.string.storage_local_cache_section),
            description = stringResource(Res.string.settings_tab_storage),
            keywords = listOf("cache", "sqlite", "clear", "storage", "缓存", "清理", "存储"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "export",
            tab = SettingsTab.STORAGE_DATA,
            title = stringResource(Res.string.settings_export_section),
            description = stringResource(Res.string.settings_tab_storage),
            keywords = listOf("export", "markdown", "json", "history", "导出", "记录"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "dev-mode",
            tab = SettingsTab.ADVANCED,
            title = stringResource(Res.string.settings_dev_mode),
            description = stringResource(Res.string.settings_tab_advanced),
            keywords = listOf("developer", "id", "copy", "debug", "开发者", "复制"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "runtime-logs",
            tab = SettingsTab.ADVANCED,
            title = stringResource(Res.string.settings_runtime_logs),
            description = stringResource(Res.string.settings_tab_advanced),
            keywords = listOf("log", "diagnostics", "error", "日志", "诊断"),
        ),
    )
    if (!isMobile) {
        add(
            SettingsSearchEntry(
                id = "desktop-window",
                tab = SettingsTab.ADVANCED,
                title = stringResource(Res.string.settings_desktop_custom_titlebar),
                description = stringResource(Res.string.settings_tab_advanced),
                keywords = listOf("window", "titlebar", "frameless", "tray", "桌面", "无边框", "托盘"),
            ),
        )
    }
    add(
        SettingsSearchEntry(
            id = "reset-defaults",
            tab = SettingsTab.ADVANCED,
            title = stringResource(Res.string.settings_reset_defaults),
            description = stringResource(Res.string.settings_tab_advanced),
            keywords = listOf("reset", "default", "重置", "默认"),
        ),
    )
    add(
        SettingsSearchEntry(
            id = "about",
            tab = SettingsTab.ABOUT,
            title = stringResource(Res.string.about_section_title),
            description = stringResource(Res.string.settings_tab_about),
            keywords = listOf("about", "version", "license", "apache", "关于", "版本", "许可"),
        ),
    )
}

@Composable
private fun settingsTabTitle(tab: SettingsTab): String = when (tab) {
    SettingsTab.MY_ACCOUNT -> stringResource(Res.string.settings_tab_my_account)
    SettingsTab.APPEARANCE_DISPLAY -> stringResource(Res.string.settings_tab_appearance_display)
    SettingsTab.CHAT_INPUT -> stringResource(Res.string.settings_tab_chat_input)
    SettingsTab.NOTIFICATIONS_PRESENCE -> stringResource(Res.string.settings_tab_notifications_presence)
    SettingsTab.VOICE_AUDIO -> stringResource(Res.string.settings_tab_voice_audio)
    SettingsTab.NETWORK_CONNECTION -> stringResource(Res.string.settings_tab_network_connection)
    SettingsTab.STORAGE_DATA -> stringResource(Res.string.settings_tab_storage)
    SettingsTab.ADVANCED -> stringResource(Res.string.settings_tab_advanced)
    SettingsTab.ABOUT -> stringResource(Res.string.settings_tab_about)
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
        SettingsTab.NETWORK_CONNECTION -> NetworkConnectionSettingsContent(state = state, store = store)
        SettingsTab.STORAGE_DATA -> StorageSettingsContent(state = state, store = store)
        SettingsTab.ADVANCED -> AdvancedSettingsContent(
            state = state,
            store = store,
            platformInfo = platformInfo,
        )
        SettingsTab.ABOUT -> AboutSettingsContent(platformInfo = platformInfo)
    }
}
