package com.example.media

import com.example.model.AbLoopState

object AbLoopHelper {
  private const val MIN_LOOP_SPAN_MS = 250L

  fun setPointA(current: AbLoopState, posMs: Long, durationMs: Long): AbLoopState {
    val safeDur = durationMs.coerceAtLeast(0L)
    val clampedA = if (safeDur > 0L) posMs.coerceIn(0L, safeDur) else posMs.coerceAtLeast(0L)
    val existingB = current.pointBMs
    return if (existingB != null && existingB >= clampedA + MIN_LOOP_SPAN_MS) {
      current.copy(pointAMs = clampedA, enabled = true)
    } else {
      AbLoopState(pointAMs = clampedA, pointBMs = null, enabled = false)
    }
  }

  fun setPointB(current: AbLoopState, posMs: Long, durationMs: Long): AbLoopState {
    val safeDur = durationMs.coerceAtLeast(0L)
    val clampedPos = if (safeDur > 0L) posMs.coerceIn(0L, safeDur) else posMs.coerceAtLeast(0L)
    val baseA = current.pointAMs ?: 0L
    val (rawA, rawB) =
      if (clampedPos < baseA) clampedPos to baseA else baseA to clampedPos
    val adjustedB =
      if (rawB - rawA < MIN_LOOP_SPAN_MS) {
        val candidate = rawA + MIN_LOOP_SPAN_MS
        if (safeDur > 0L) candidate.coerceAtMost(safeDur) else candidate
      } else {
        rawB
      }
    return if (adjustedB > rawA) {
      AbLoopState(pointAMs = rawA, pointBMs = adjustedB, enabled = true)
    } else {
      AbLoopState(pointAMs = rawA, pointBMs = null, enabled = false)
    }
  }

  fun toggleLoop(current: AbLoopState): AbLoopState {
    return if (current.isConfigured) {
      current.copy(enabled = !current.enabled)
    } else {
      current.copy(enabled = false)
    }
  }

  fun clear(): AbLoopState = AbLoopState()

  fun resolveLoopSeekMs(
    positionMs: Long,
    durationMs: Long,
    state: AbLoopState,
  ): Long? {
    if (!state.enabled) return null
    val a = state.pointAMs ?: return null
    val b = state.pointBMs ?: return null
    if (b <= a) return null
    val effectiveA = if (durationMs > 0L) a.coerceIn(0L, (durationMs - 1L).coerceAtLeast(0L)) else a
    val effectiveB = if (durationMs > 0L) b.coerceAtMost(durationMs) else b
    if (effectiveB <= effectiveA) return null
    return if (positionMs >= effectiveB) effectiveA else null
  }
}
