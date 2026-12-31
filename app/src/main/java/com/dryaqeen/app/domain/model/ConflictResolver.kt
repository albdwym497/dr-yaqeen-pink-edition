package com.dryaqeen.app.domain.model

/**
 * Deterministic version + device + timestamp conflict detector and safe resolver.
 * Never silently discards user edits when the same note, summary, or lecture metadata
 * is modified independently on both a phone and a tablet.
 */
object ConflictResolver {

    sealed class Evaluation {
        data object AcceptLocal : Evaluation()
        data object AcceptRemote : Evaluation()
        data class ConflictDetected(val reasonAr: String) : Evaluation()
    }

    data class RecordSnapshot(
        val version: Int,
        val updatedAtMs: Long,
        val deviceId: String,
        val content: String,
    )

    fun evaluate(local: RecordSnapshot, remote: RecordSnapshot): Evaluation {
        // Identical content requires no conflict copy
        if (local.content == remote.content) {
            return if (remote.version >= local.version) Evaluation.AcceptRemote else Evaluation.AcceptLocal
        }
        // Same device sequential edit — newer version/timestamp wins
        if (local.deviceId == remote.deviceId) {
            return if (local.version > remote.version ||
                (local.version == remote.version && local.updatedAtMs >= remote.updatedAtMs)
            ) Evaluation.AcceptLocal else Evaluation.AcceptRemote
        }
        // Different devices diverged with equal or overlapping versions -> preserve BOTH!
        if (local.version == remote.version) {
            return Evaluation.ConflictDetected(
                "تم تعديل نفس العنصر على جهازين مختلفين في نفس الإصدار (v${local.version}). لن يُحذف أي تعديل تلقائياً.",
            )
        }
        // Remote ahead AND local edited more recently after remote timestamp -> true concurrent conflict
        if (remote.version > local.version && local.updatedAtMs > remote.updatedAtMs) {
            return Evaluation.ConflictDetected(
                "تعديل محلي أحدث من نسخة السحابة ذات الإصدار الأعلى (محلي v${local.version} / سحابي v${remote.version}).",
            )
        }
        if (local.version > remote.version && remote.updatedAtMs > local.updatedAtMs) {
            return Evaluation.ConflictDetected(
                "تعديل سحابي أحدث من النسخة المحلية ذات الإصدار الأعلى (محلي v${local.version} / سحابي v${remote.version}).",
            )
        }
        return if (local.version > remote.version) Evaluation.AcceptLocal else Evaluation.AcceptRemote
    }

    fun resolve(
        local: RecordSnapshot,
        remote: RecordSnapshot,
        choice: ConflictResolutionChoice,
    ): Pair<String, String?> = when (choice) {
        ConflictResolutionChoice.KEEP_LOCAL -> local.content to null
        ConflictResolutionChoice.KEEP_REMOTE -> remote.content to null
        ConflictResolutionChoice.KEEP_BOTH_COPY -> local.content to remote.content
    }
}
