package com.aliftools.admin.ui.viewmodel

import com.aliftools.admin.data.api.ActionResponse
import com.aliftools.admin.data.repository.AdminRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoleHierarchyViewModelTest {

    private val repository = mockk<AdminRepository>()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun hierarchy(
        ranks: Map<String, Any?>,
        defaults: Map<String, Any?> = mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250, "user" to 0),
    ): Map<String, Any?> = mapOf("ranks" to ranks, "defaultRanks" to defaults)

    @Test
    fun `load success exposes ranks and defaults`() = runTest {
        coEvery { repository.roleHierarchy() } returns Result.success(
            hierarchy(ranks = mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250, "user" to 0)),
        )

        val vm = RoleHierarchyViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state is RoleHierarchyUiState.Success)
        val data = (state as RoleHierarchyUiState.Success).data
        assertEquals(mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250, "user" to 0), data.ranks)
        assertEquals(mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250, "user" to 0), data.defaultRanks)
    }

    @Test
    fun `numeric and string ranks are parsed and invalid entries dropped`() = runTest {
        coEvery { repository.roleHierarchy() } returns Result.success(
            hierarchy(
                ranks = mapOf(
                    "superadmin" to 1000,            // Number
                    "admin" to "500",                // numeric String
                    "staff" to 250,                  // Number
                    "user" to "not-a-number",        // invalid -> dropped
                    "extra" to null,                 // null -> dropped
                ),
            ),
        )

        val vm = RoleHierarchyViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state is RoleHierarchyUiState.Success)
        assertEquals(
            mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250),
            (state as RoleHierarchyUiState.Success).data.ranks,
        )
    }

    @Test
    fun `missing or non-map ranks become empty`() = runTest {
        coEvery { repository.roleHierarchy() } returns Result.success(mapOf("ranks" to "nope"))

        val vm = RoleHierarchyViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state is RoleHierarchyUiState.Success)
        assertEquals(emptyMap<String, Int>(), (state as RoleHierarchyUiState.Success).data.ranks)
        assertEquals(emptyMap<String, Int>(), (state as RoleHierarchyUiState.Success).data.defaultRanks)
    }

    @Test
    fun `load failure surfaces error state`() = runTest {
        coEvery { repository.roleHierarchy() } returns Result.failure(RuntimeException("network down"))

        val vm = RoleHierarchyViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state is RoleHierarchyUiState.Error)
        assertEquals("network down", (state as RoleHierarchyUiState.Error).message)
    }

    @Test
    fun `saveRanks sends string values and reloads`() = runTest {
        coEvery { repository.roleHierarchy() } returns Result.success(hierarchy(ranks = emptyMap()))
        coEvery { repository.saveRoleRanks(any()) } returns Result.success(ActionResponse(message = "ok"))

        val vm = RoleHierarchyViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        vm.saveRanks(mapOf("admin" to 50, "staff" to 100))
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { repository.saveRoleRanks(mapOf("admin" to "50", "staff" to "100")) }
        // onSuccess reloads; roleHierarchy called once on init + once after save.
        coVerify(atLeast = 2) { repository.roleHierarchy() }
    }

    @Test
    fun `resetRanks resets and reloads`() = runTest {
        coEvery { repository.roleHierarchy() } returns Result.success(hierarchy(ranks = emptyMap()))
        coEvery { repository.resetRoleRanks() } returns Result.success(ActionResponse(message = "reset"))

        val vm = RoleHierarchyViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        vm.resetRanks()
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { repository.resetRoleRanks() }
        coVerify(atLeast = 2) { repository.roleHierarchy() }
    }
}
