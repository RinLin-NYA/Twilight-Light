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

import moe.asahinahotaru.twilight.light.domain.state.SettingsTab

data class SettingsSearchEntry(
    val id: String,
    val tab: SettingsTab,
    val title: String,
    val description: String,
    val keywords: List<String> = emptyList(),
)

object SettingsSearchIndex {
    fun filter(
        entries: List<SettingsSearchEntry>,
        query: String,
    ): List<SettingsSearchEntry> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        return entries.filter { entry ->
            val haystack = buildString {
                append(entry.title.lowercase())
                append(' ')
                append(entry.description.lowercase())
                if (entry.keywords.isNotEmpty()) {
                    append(' ')
                    append(entry.keywords.joinToString(" ").lowercase())
                }
            }
            tokens.all { token -> haystack.contains(token) }
        }
    }
}
