package com.example.core.automation

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationRoutineRunnerTest {

    @Test
    fun executeRoutineSuspending_runsStepsSequentiallyIncludingDelay() = runBlocking {
        val runner = AutomationRoutineRunner()
        val executed = mutableListOf<String>()
        val routine = AutomationRoutine(
            id = "test_seq",
            name = "Test Sequence",
            steps = listOf(
                AutomationStep(AutomationStepType.SHELL_COMMAND, "Echo 1", arg1 = "echo 1"),
                AutomationStep(AutomationStepType.DELAY_MS, "Short wait", arg1 = "15"),
                AutomationStep(AutomationStepType.SET_VOLUME, "Set Vol", arg1 = "8")
            )
        )

        val result = runner.executeRoutineSuspending(
            routine = routine,
            executor = AutomationStepExecutor { step ->
                executed.add(step.label)
                Result.success("ok:${step.arg1}")
            }
        )

        assertTrue(result.isSuccess)
        assertEquals(listOf("Echo 1", "Set Vol"), executed)
        assertFalse(runner.state.value.isRunning)
        assertEquals(3, runner.state.value.logs.size)
        runner.release()
    }

    @Test
    fun executeRoutineSuspending_stopsOnFirstStepFailure() = runBlocking {
        val runner = AutomationRoutineRunner()
        val executed = mutableListOf<String>()
        val routine = AutomationRoutine(
            id = "test_fail",
            name = "Failing Sequence",
            steps = listOf(
                AutomationStep(AutomationStepType.SHELL_COMMAND, "Step 1", arg1 = "cmd1"),
                AutomationStep(AutomationStepType.SHELL_COMMAND, "Step 2", arg1 = "cmd2"),
                AutomationStep(AutomationStepType.SHELL_COMMAND, "Step 3", arg1 = "cmd3")
            )
        )

        val result = runner.executeRoutineSuspending(
            routine = routine,
            executor = AutomationStepExecutor { step ->
                executed.add(step.label)
                if (step.label == "Step 2") Result.failure(IllegalStateException("bridge offline"))
                else Result.success("ok")
            }
        )

        assertTrue(result.isFailure)
        assertEquals(listOf("Step 1", "Step 2"), executed)
        assertNotNull(runner.state.value.lastError)
        assertFalse(runner.state.value.isRunning)
        runner.release()
    }
}
