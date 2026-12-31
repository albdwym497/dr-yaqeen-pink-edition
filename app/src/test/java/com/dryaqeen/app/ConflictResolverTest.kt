package com.dryaqeen.app

import com.dryaqeen.app.domain.model.ConflictResolutionChoice
import com.dryaqeen.app.domain.model.ConflictResolver
import com.dryaqeen.app.domain.model.ConflictResolver.Evaluation
import com.dryaqeen.app.domain.model.ConflictResolver.RecordSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictResolverTest {

    @Test
    fun identicalContentAcceptsNewerVersionWithoutConflict() {
        val local = RecordSnapshot(version = 2, updatedAtMs = 1000L, deviceId = "phone", content = "Anatomy note")
        val remote = RecordSnapshot(version = 3, updatedAtMs = 1200L, deviceId = "tablet", content = "Anatomy note")
        assertTrue(ConflictResolver.evaluate(local, remote) is Evaluation.AcceptRemote)
    }

    @Test
    fun sameDeviceSequentialEditAcceptsHigherVersion() {
        val local = RecordSnapshot(version = 4, updatedAtMs = 2000L, deviceId = "phone", content = "v4 local")
        val remote = RecordSnapshot(version = 3, updatedAtMs = 1000L, deviceId = "phone", content = "v3 cloud")
        assertTrue(ConflictResolver.evaluate(local, remote) is Evaluation.AcceptLocal)
    }

    @Test
    fun divergentEditsAcrossDevicesSameVersionTriggerConflict() {
        val local = RecordSnapshot(version = 2, updatedAtMs = 1500L, deviceId = "phone", content = "Phone edit")
        val remote = RecordSnapshot(version = 2, updatedAtMs = 1600L, deviceId = "tablet", content = "Tablet edit")
        assertTrue(ConflictResolver.evaluate(local, remote) is Evaluation.ConflictDetected)
    }

    @Test
    fun concurrentVersionTimestampInversionTriggersConflict() {
        val local = RecordSnapshot(version = 2, updatedAtMs = 3000L, deviceId = "phone", content = "Phone later edit")
        val remote = RecordSnapshot(version = 3, updatedAtMs = 2000L, deviceId = "tablet", content = "Tablet earlier edit")
        assertTrue(ConflictResolver.evaluate(local, remote) is Evaluation.ConflictDetected)
    }

    @Test
    fun keepBothResolutionPreservesBothSnapshotsWithoutDataLoss() {
        val local = RecordSnapshot(version = 2, updatedAtMs = 1500L, deviceId = "phone", content = "A")
        val remote = RecordSnapshot(version = 2, updatedAtMs = 1600L, deviceId = "tablet", content = "B")
        val (kept, copy) = ConflictResolver.resolve(local, remote, ConflictResolutionChoice.KEEP_BOTH_COPY)
        assertEquals("A", kept)
        assertEquals("B", copy)

        val (onlyLocal, noCopy) = ConflictResolver.resolve(local, remote, ConflictResolutionChoice.KEEP_LOCAL)
        assertEquals("A", onlyLocal)
        assertNull(noCopy)
    }
}
