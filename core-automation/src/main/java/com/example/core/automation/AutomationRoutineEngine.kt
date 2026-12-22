package com.example.core.automation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class AutomationStepType(val id: String, val label: String) {
    WAKE_ON_LAN("wol", "Wake-on-LAN"),
    SHELL_COMMAND("shell", "Shell Command"),
    LAUNCH_APP("launch_app", "Launch App"),
    SET_VOLUME("set_volume", "Set Media Volume"),
    SET_DARK_MODE("set_dark_mode", "Dark Mode"),
    SET_DND("set_dnd", "Do Not Disturb"),
    QUICK_TOGGLE("quick_toggle", "Quick Toggle"),
    DELAY_MS("delay_ms", "Wait Delay"),
    HID_KEY_COMBO("hid_key", "HID Key Combo"),
    START_REMOTE_MODE("start_remote", "Start Remote Mode");

    companion object {
        fun fromId(id: String?): AutomationStepType =
            entries.firstOrNull { it.id == id } ?: SHELL_COMMAND
    }
}

data class AutomationStep(
    val type: AutomationStepType,
    val label: String,
    val arg1: String = "",
    val arg2: String = ""
)

data class AutomationRoutine(
    val id: String,
    val name: String,
    val description: String = "",
    val steps: List<AutomationStep> = emptyList(),
    val isBuiltIn: Boolean = false
)

data class AutomationRunState(
    val isRunning: Boolean = false,
    val activeRoutineId: String? = null,
    val activeRoutineName: String = "",
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val lastStatus: String = "Idle",
    val lastError: String? = null,
    val logs: List<String> = emptyList()
)

fun interface AutomationStepExecutor {
    suspend fun execute(step: AutomationStep): Result<String>
}

object AutomationRoutineCodec {
    val BUILT_IN_ROUTINES: List<AutomationRoutine> = listOf(
        AutomationRoutine(
            id = "builtin_desk_ready",
            name = "Desk Ready",
            description = "Wake Home PC, switch Dark Mode ON, and open Virtual Display",
            steps = listOf(
                AutomationStep(AutomationStepType.WAKE_ON_LAN, "Wake Home PC"),
                AutomationStep(AutomationStepType.SET_DARK_MODE, "Enable Dark Mode", arg1 = "yes"),
                AutomationStep(AutomationStepType.DELAY_MS, "Wait 400ms", arg1 = "400"),
                AutomationStep(AutomationStepType.START_REMOTE_MODE, "Switch to Virtual Display", arg1 = "virtual_display")
            ),
            isBuiltIn = true
        ),
        AutomationRoutine(
            id = "builtin_night_quiet",
            name = "Night Quiet",
            description = "Enable Priority DND, Dark Mode ON, and mute media volume",
            steps = listOf(
                AutomationStep(AutomationStepType.SET_DND, "Enable Priority DND", arg1 = "priority"),
                AutomationStep(AutomationStepType.SET_DARK_MODE, "Enable Dark Mode", arg1 = "yes"),
                AutomationStep(AutomationStepType.SET_VOLUME, "Mute Media Volume", arg1 = "0")
            ),
            isBuiltIn = true
        ),
        AutomationRoutine(
            id = "builtin_game_ready",
            name = "Gaming Ready",
            description = "Enable DND, raise media volume, and switch to Game Mode",
            steps = listOf(
                AutomationStep(AutomationStepType.SET_DND, "Enable Alarms-only DND", arg1 = "alarms"),
                AutomationStep(AutomationStepType.SET_VOLUME, "Set Media Volume to 12", arg1 = "12"),
                AutomationStep(AutomationStepType.START_REMOTE_MODE, "Switch to Game Mode", arg1 = "game_mode")
            ),
            isBuiltIn = true
        )
    )

    fun serializeCustomRoutines(routines: List<AutomationRoutine>): String {
        val arr = JSONArray()
        routines.filterNot { it.isBuiltIn }.forEach { r ->
            val stepsArr = JSONArray()
            r.steps.forEach { s ->
                stepsArr.put(
                    JSONObject()
                        .put("type", s.type.id)
                        .put("label", s.label)
                        .put("arg1", s.arg1)
                        .put("arg2", s.arg2)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("description", r.description)
                    .put("steps", stepsArr)
            )
        }
        return arr.toString()
    }

    fun deserializeCustomRoutines(raw: String): List<AutomationRoutine> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
                    val steps = buildList {
                        for (j in 0 until stepsArr.length()) {
                            val so = stepsArr.optJSONObject(j) ?: continue
                            add(
                                AutomationStep(
                                    type = AutomationStepType.fromId(so.optString("type")),
                                    label = so.optString("label").ifBlank { "Step ${j + 1}" },
                                    arg1 = so.optString("arg1"),
                                    arg2 = so.optString("arg2")
                                )
                            )
                        }
                    }
                    if (steps.isNotEmpty()) {
                        add(
                            AutomationRoutine(
                                id = id,
                                name = name,
                                description = obj.optString("description"),
                                steps = steps,
                                isBuiltIn = false
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Executes multi-step automation routines sequentially with live progress telemetry and cancellation.
 */
class AutomationRoutineRunner(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val _state = MutableStateFlow(AutomationRunState())
    val state: StateFlow<AutomationRunState> = _state.asStateFlow()

    private var activeJob: Job? = null

    fun runRoutine(
        routine: AutomationRoutine,
        executor: AutomationStepExecutor,
        onComplete: (success: Boolean, summary: String) -> Unit = { _, _ -> }
    ) {
        if (routine.steps.isEmpty()) {
            _state.update {
                it.copy(
                    isRunning = false,
                    lastStatus = "${routine.name}: no steps configured",
                    lastError = "Routine has no steps"
                )
            }
            onComplete(false, "Routine has no steps")
            return
        }
        activeJob?.cancel()
        activeJob = scope.launch {
            executeRoutineSuspending(routine, executor, onComplete)
        }
    }

    suspend fun executeRoutineSuspending(
        routine: AutomationRoutine,
        executor: AutomationStepExecutor,
        onComplete: (success: Boolean, summary: String) -> Unit = { _, _ -> }
    ): Result<String> {
        val total = routine.steps.size
        val stepLogs = mutableListOf<String>()
        _state.value = AutomationRunState(
            isRunning = true,
            activeRoutineId = routine.id,
            activeRoutineName = routine.name,
            currentStepIndex = 0,
            totalSteps = total,
            lastStatus = "Starting ${routine.name} ($total steps)…",
            lastError = null,
            logs = emptyList()
        )
        try {
            for ((index, step) in routine.steps.withIndex()) {
                _state.update {
                    it.copy(
                        currentStepIndex = index + 1,
                        lastStatus = "[${index + 1}/$total] ${step.label}"
                    )
                }
                val stepResult = if (step.type == AutomationStepType.DELAY_MS) {
                    val waitMs = step.arg1.trim().toLongOrNull()?.coerceIn(10L, 30_000L) ?: 300L
                    delay(waitMs)
                    Result.success("Waited ${waitMs}ms")
                } else {
                    executor.execute(step)
                }

                val ok = stepResult.isSuccess
                val detail = stepResult.getOrElse { it.message ?: "Failed" }
                val line = "${if (ok) "OK" else "ERR"} [${index + 1}/$total] ${step.label}: $detail"
                stepLogs.add(line)
                _state.update { it.copy(logs = stepLogs.toList()) }
                if (!ok) {
                    val summary = "${routine.name} failed at step ${index + 1}: $detail"
                    _state.update {
                        it.copy(
                            isRunning = false,
                            activeRoutineId = null,
                            lastStatus = summary,
                            lastError = detail
                        )
                    }
                    onComplete(false, summary)
                    return Result.failure(IllegalStateException(summary))
                }
            }
            val summary = "${routine.name} completed ($total/$total steps)"
            _state.update {
                it.copy(
                    isRunning = false,
                    activeRoutineId = null,
                    lastStatus = summary,
                    lastError = null
                )
            }
            onComplete(true, summary)
            return Result.success(summary)
        } catch (ce: CancellationException) {
            val summary = "${routine.name} cancelled"
            _state.update {
                it.copy(
                    isRunning = false,
                    activeRoutineId = null,
                    lastStatus = summary,
                    lastError = null
                )
            }
            onComplete(false, summary)
            throw ce
        }
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _state.update {
            if (it.isRunning) it.copy(isRunning = false, activeRoutineId = null, lastStatus = "Cancelled")
            else it
        }
    }

    fun release() {
        cancel()
        scope.cancel()
    }
}
