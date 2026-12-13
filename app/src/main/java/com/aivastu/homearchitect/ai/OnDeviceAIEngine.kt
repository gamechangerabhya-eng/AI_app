package com.aivastu.homearchitect.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File

class OnDeviceAIEngine(private val context: Context) : AutoCloseable {
    private var engine: Engine? = null

    fun modelFile(): File = File(context.filesDir, "models/Gemma3-1B-IT.litertlm")

    suspend fun initializeModel(): Boolean = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val model = modelFile()
        if (!model.exists()) return@withContext false
        try {
            val config = EngineConfig(modelPath = model.absolutePath, backend = Backend.CPU)
            Engine(config).also {
                it.initialize()
                engine = it
            }
            true
        } catch (_: Throwable) {
            engine?.close()
            engine = null
            false
        }
    }

    fun generateResponse(prompt: String): Flow<String> = flow {
        val conversation = engine?.createConversation()
        if (conversation == null) {
            emit("On-device model unavailable. Deterministic floor-plan generation is active.")
            return@flow
        }
        conversation.use {
            it.sendMessageAsync(Message.of(prompt))
                .collect { message -> emit(message.toString()) }
        }
    }.flowOn(Dispatchers.IO)

    fun isAvailable(): Boolean = engine != null

    override fun close() {
        engine?.close()
        engine = null
    }
}
