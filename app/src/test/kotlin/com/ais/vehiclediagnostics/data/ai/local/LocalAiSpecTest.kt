package com.ais.vehiclediagnostics.data.ai.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAiSpecTest {

    @Test
    fun modelPinIsComplete() {
        assertEquals(343_490_560L, LocalAiSpec.MODEL_SIZE_BYTES)
        assertEquals(64, LocalAiSpec.MODEL_SHA256.length)
        assertTrue(LocalAiSpec.MODEL_URL.contains(LocalAiSpec.MODEL_REVISION))
        assertTrue(LocalAiSpec.MODEL_URL.endsWith(LocalAiSpec.MODEL_FILE))
    }

    @Test
    fun downloadFractionClamps() {
        assertEquals(0.5f, LocalModelState.Downloading(50, 100).fraction, 0.001f)
        assertEquals(1f, LocalModelState.Downloading(200, 100).fraction, 0.001f)
        assertEquals(0f, LocalModelState.Downloading(0, 0).fraction, 0.001f)
    }

    @Test
    fun modesParse() {
        assertEquals(OrionEngineMode.AUTO, OrionEngineMode.valueOf("AUTO"))
        assertEquals(OrionEngineMode.LOCAL, OrionEngineMode.valueOf("LOCAL"))
        assertEquals(OrionEngineMode.CLOUD, OrionEngineMode.valueOf("CLOUD"))
    }

    @Test
    fun localPromptStatesLimits() {
        assertTrue(OrionLocalPrompt.SYSTEM.contains("no internet"))
        assertTrue(OrionLocalPrompt.SYSTEM.contains("Never invent"))
    }
}
