package com.example.core.sync

import java.util.UUID

/**
 * Sync architecture contracts prepared for future multi-device synchronization.
 * V1 operates 100% offline-first on a single Android device without forcing cloud subscriptions.
 */
enum class SyncState {
    PENDING,
    SYNCED,
    CONFLICT
}

enum class ConflictStrategy {
    LAST_WRITE_WINS,
    SERVER_WINS,
    MANUAL_REVIEW
}

sealed interface SyncStatus {
    data object LocalOnly : SyncStatus
    data class Ready(val pendingChangesCount: Int) : SyncStatus
    data class Syncing(val progress: Float) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

data class SyncConflict(
    val entityType: String,
    val entityId: String,
    val localUpdatedAt: Long,
    val remoteUpdatedAt: Long,
    val localPayloadJson: String,
    val remotePayloadJson: String
)

data class SyncBatchResult(
    val pushedCount: Int,
    val pulledCount: Int,
    val conflicts: List<SyncConflict>
)

interface SyncAdapter {
    val isConfigured: Boolean
    suspend fun pushPendingChanges(deviceId: String): Result<Int>
    suspend fun pullRemoteChanges(sinceTimestamp: Long): Result<SyncBatchResult>
    suspend fun resolveConflict(conflict: SyncConflict, strategy: ConflictStrategy): Result<Unit>
}

class LocalOnlySyncAdapter : SyncAdapter {
    override val isConfigured: Boolean = false

    override suspend fun pushPendingChanges(deviceId: String): Result<Int> =
        Result.success(0)

    override suspend fun pullRemoteChanges(sinceTimestamp: Long): Result<SyncBatchResult> =
        Result.success(SyncBatchResult(pushedCount = 0, pulledCount = 0, conflicts = emptyList()))

    override suspend fun resolveConflict(conflict: SyncConflict, strategy: ConflictStrategy): Result<Unit> =
        Result.success(Unit)
}

fun newUuid(): String = UUID.randomUUID().toString()
