/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.domain.state

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.nako.NakoHistoryItem
import moe.asahinahotaru.twilight.light.protocol.nako.NakoProtocol
import moe.asahinahotaru.twilight.light.protocol.nako.NakoTrigger
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleValidationResult
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import kotlin.time.Clock

/**
 * Handles Nako AI streaming/context resets and Roleplay ("语C") role management for [TwilightAppStore].
 */
internal class TwilightStoreNakoRoleplay(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val cacheRepository get() = store.cacheRepository

    fun clearCurrentNakoContext() {
        val current = state.value
        val now = Clock.System.now().toEpochMilliseconds()
        val scopeKey = when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> "room:${current.activeRoomId}"
            WorkspaceSection.MANAGED_ROOMS -> "managed:${current.activeManagedRoomId ?: return}"
            WorkspaceSection.DIRECT_MESSAGES -> "dm:${current.activeDmId ?: return}"
        }
        (store.accountScope ?: store.rootScope).launch {
            cacheRepository.runDbOp("clearCurrentNakoContext") {
                cacheRepository.saveNakoClearTimestamp(current.activeSlot, scopeKey, now)
            }
        }
        state.update { it.copy(statusBanner = "Cleared Nako AI conversation context for this channel.") }
    }

    fun cancelNakoStreaming() {
        store.nakoStreamJob?.cancel()
        store.nakoStreamJob = null
        state.update { it.copy(nakoStreaming = null) }
    }

    fun selectRoleplayRole(roleName: String?) {
        val current = state.value
        val resolved = roleName?.takeIf { it in current.allRoleplayRoles }
        val now = Clock.System.now().toEpochMilliseconds()
        (store.accountScope ?: store.rootScope).launch {
            cacheRepository.runDbOp("selectRoleplayRole") {
                cacheRepository.saveRoleplayActiveRole(current.activeSlot, resolved, now)
            }
        }
        state.update { it.copy(roleplayActiveRole = resolved, showRoleplayDialog = false) }
    }

    fun addRoleplayCustomRole(rawName: String): String? {
        val current = state.value
        if (current.roleplayCustomRoles.size >= RoleplayProtocol.MAX_CUSTOM_ROLES) {
            return "Maximum of ${RoleplayProtocol.MAX_CUSTOM_ROLES} custom roles reached."
        }
        val check = RoleplayProtocol.validateRoleName(rawName, current.allRoleplayRoles)
        if (check is RoleValidationResult.Invalid) {
            return check.message
        }
        val validName = (check as RoleValidationResult.Valid).name
        val updated = current.roleplayCustomRoles + validName
        val now = Clock.System.now().toEpochMilliseconds()
        (store.accountScope ?: store.rootScope).launch {
            cacheRepository.runDbOp("addRoleplayCustomRole") {
                cacheRepository.saveRoleplayCustomRoles(current.activeSlot, updated, now)
                cacheRepository.saveRoleplayActiveRole(current.activeSlot, validName, now)
            }
        }
        state.update {
            it.copy(
                roleplayCustomRoles = updated,
                roleplayActiveRole = validName,
                showRoleplayDialog = false,
            )
        }
        return null
    }

    fun removeRoleplayCustomRole(roleName: String) {
        val current = state.value
        if (roleName !in current.roleplayCustomRoles) return
        val updated = current.roleplayCustomRoles.filterNot { it == roleName }
        val nextActive = if (current.roleplayActiveRole == roleName) null else current.roleplayActiveRole
        val now = Clock.System.now().toEpochMilliseconds()
        (store.accountScope ?: store.rootScope).launch {
            cacheRepository.runDbOp("removeRoleplayCustomRole") {
                cacheRepository.saveRoleplayCustomRoles(current.activeSlot, updated, now)
                cacheRepository.saveRoleplayActiveRole(current.activeSlot, nextActive, now)
            }
        }
        state.update {
            it.copy(
                roleplayCustomRoles = updated,
                roleplayActiveRole = nextActive,
            )
        }
    }

    internal fun triggerRoomNakoReply(current: TwilightUiState, trigger: NakoTrigger) {
        if (!current.isAuthenticated) {
            state.update { it.copy(statusBanner = "Sign in with SEKAI Pass to invoke ${trigger.persona.displayName}.") }
            return
        }
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        val roomId = current.activeRoomId
        val slot = current.activeSlot

        store.nakoStreamJob?.cancel()
        state.update {
            it.copy(
                nakoStreaming = NakoStreamingState(
                    persona = trigger.persona,
                    targetChannelKind = AccountCacheRepository.CHANNEL_ROOM,
                    targetChannelId = roomId,
                ),
            )
        }

        store.nakoStreamJob = scope.launch {
            try {
                val clearTs = cacheRepository.runDbOp("getNakoClearTimestamp") {
                    cacheRepository.getNakoClearTimestamp(slot, "room:$roomId")
                }
                val history = current.messages
                    .asSequence()
                    .filter { it.createdAtMs > clearTs && it.deliveryState == DeliveryState.SENT }
                    .toList()
                    .takeLast(15)
                    .map { msg ->
                        val aiDecoded = NakoProtocol.decodeForwardedMessage(msg.content)
                        if (aiDecoded != null) {
                            NakoHistoryItem(
                                userId = aiDecoded.persona.displayName,
                                message = aiDecoded.body,
                                isBot = true,
                            )
                        } else {
                            val rpDecoded = RoleplayProtocol.decode(roomId, msg.content)
                            NakoHistoryItem(
                                userId = rpDecoded?.roleName ?: msg.senderName,
                                message = rpDecoded?.body ?: msg.content,
                                isBot = false,
                            )
                        }
                    }

                val token = store.sessionEvents.obtainAccessToken(current.activeServer, slot, client, false)
                val result = store.nakoAiClient.streamChat(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    persona = trigger.persona,
                    userId = current.activeDisplayName,
                    prompt = trigger.prompt,
                    history = history,
                    stream = true,
                    onDelta = { contentDelta, reasoningDelta ->
                        state.update { s ->
                            val existing = s.nakoStreaming ?: return@update s
                            s.copy(
                                nakoStreaming = existing.copy(
                                    content = existing.content + contentDelta,
                                    reasoning = existing.reasoning + reasoningDelta,
                                ),
                            )
                        }
                    },
                )
                val chunks = NakoProtocol.encodeForwardedChunks(trigger.persona, result.fullContent)
                for ((index, chunk) in chunks.withIndex()) {
                    if (index > 0) delay(120L)
                    val cid = ChatRoomProtocol.generateClientMessageId(Clock.System.now().toEpochMilliseconds() + index)
                    store.roomConnectionPool?.publicSocket(roomId)?.sendMessage(chunk, cid)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TwilightLogBuffer.error("Nako", "Nako AI request failed: ${e.message}", e)
                state.update { it.copy(statusBanner = e.message ?: "Nako AI request failed") }
            } finally {
                state.update { s ->
                    if (s.nakoStreaming?.targetChannelId == roomId &&
                        s.nakoStreaming.targetChannelKind == AccountCacheRepository.CHANNEL_ROOM
                    ) {
                        s.copy(nakoStreaming = null)
                    } else {
                        s
                    }
                }
            }
        }
    }
}
