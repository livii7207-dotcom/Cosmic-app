package com.ais.vehiclediagnostics.data.ai

/**
 * Structured cards ORION posts in chat to explain what it is DOING.
 * ORION is an agent: it runs the app's real functions itself, and
 * these cards are the visual record — status while it works, fault
 * and live-data results, recommendations, and confirmation prompts
 * before anything destructive. Plain data so the conversation can
 * be persisted and restored exactly as shown.
 */
enum class OrionCardKind { STATUS, FAULT, LIVE, RESULT, RECOMMENDATION, CONFIRM, SIMULATION }

data class OrionCardRow(val label: String, val value: String)

data class OrionCard(
    val kind: OrionCardKind,
    val title: String,
    val body: String = "",
    val rows: List<OrionCardRow> = emptyList(),
    /** CRITICAL / HIGH / MEDIUM / LOW / OK / INFO — drives the accent colour. */
    val severity: String = "INFO",
    /** Real sampled values for a waveform (e.g. O2 sensor volts). */
    val series: List<Float> = emptyList(),
    val seriesLabel: String = ""
)

/** A tappable action under an ORION message. [id] is routed by the ViewModel. */
data class OrionAction(
    val id: String,
    val label: String,
    val destructive: Boolean = false
)

object OrionActionIds {
    const val SCAN = "scan"
    const val LIVE = "live"
    const val BATTERY = "battery"
    const val VIN_READ = "vin_read"
    const val EMISSIONS = "emissions"
    const val FREEZE_FRAME = "freeze_frame"
    const val CLEAR_CODES = "clear_codes"          // proposes; needs confirm
    const val CONFIRM = "confirm"                  // confirms pending action
    const val CANCEL = "cancel"
    const val CONNECT = "nav:connection"
    const val OPEN_LIVE_DATA = "nav:livedata"
    const val OPEN_DIAGNOSTICS = "nav:diagnostics"
    const val OPEN_VIN_SCAN = "nav:vinscan"
    const val OPEN_SECURITY = "nav:security"
    fun serviceReset(id: String) = "service_reset:$id"
    fun openServiceReset(id: String) = "nav:servicereset/$id"
}

/** A labelled point ORION identified in a live-view frame (0-1000 coords). */
data class OrionPin(val x: Int, val y: Int, val label: String)

enum class OrionAttachmentKind { IMAGE, VIDEO, DOCUMENT }

/**
 * A file Liv attached in ORION chat. Copied into app-private
 * storage so history survives restart; only the path is persisted,
 * never base64 in LocalStore.
 */
data class OrionAttachment(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val mimeType: String,
    val kind: OrionAttachmentKind,
    val path: String,
    val sizeBytes: Long = 0L
)
