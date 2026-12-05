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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

    private val repository = mockk<AdminRepository>()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `load reads rows and keeps only map entries`() = runTest {
        val rowA = mapOf<String, Any?>("id" to 1, "name" to "Alpha", "status" to "active")
        val rowB = mapOf<String, Any?>("id" to 2, "name" to "Beta", "status" to "inactive")
        coEvery { repository.categories() } returns Result.success(
            mapOf(
                "rows" to listOf(
                    rowA,
                    "not-a-map",
                    42,
                    null,
                    rowB,
                ),
            ),
        )

        val vm = CategoriesViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(rowA, rowB), vm.rows.value)
        assertFalse(vm.loading.value)
    }

    @Test
    fun `load with missing rows yields empty list`() = runTest {
        coEvery { repository.categories() } returns Result.success(mapOf("total" to 0))

        val vm = CategoriesViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(emptyList<Map<String, Any?>>(), vm.rows.value)
        assertFalse(vm.loading.value)
    }

    @Test
    fun `load failure shows snack and clears loading`() = runTest {
        coEvery { repository.categories() } returns Result.failure(RuntimeException("nope"))

        val vm = CategoriesViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals("nope", vm.snack.value)
        assertFalse(vm.loading.value)
        assertEquals(emptyList<Map<String, Any?>>(), vm.rows.value)
    }

    @Test
    fun `create calls categoriesAction and reloads`() = runTest {
        coEvery { repository.categories() } returns Result.success(mapOf("rows" to emptyList<Any?>()))
        coEvery {
            repository.categoriesAction("create", null, "X", "x", null, null, null, null, null)
        } returns Result.success(ActionResponse(message = "created"))

        val vm = CategoriesViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        vm.create("X", "x")
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { repository.categoriesAction("create", null, "X", "x", null, null, null, null, null) }
        coVerify(atLeast = 2) { repository.categories() }
        assertEquals("created", vm.snack.value)
        assertFalse(vm.busy.value)
    }

    @Test
    fun `update sends all fields`() = runTest {
        coEvery { repository.categories() } returns Result.success(mapOf("rows" to emptyList<Any?>()))
        coEvery { repository.categoriesAction(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.success(ActionResponse(message = "updated"))

        val vm = CategoriesViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        vm.update(id = 7, name = "N", icon = "i", description = "d", accent = "blue", sortOrder = 3, status = "active")
        dispatcher.scheduler.advanceUntilIdle()

        coVerify {
            repository.categoriesAction("update", 7, "N", null, "i", "d", "blue", 3, "active")
        }
    }

    @Test
    fun `toggle and delete send id`() = runTest {
        coEvery { repository.categories() } returns Result.success(mapOf("rows" to emptyList<Any?>()))
        coEvery { repository.categoriesAction(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.success(ActionResponse(message = "ok"))

        val vm = CategoriesViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        vm.toggle(5)
        dispatcher.scheduler.advanceUntilIdle()
        vm.delete(9)
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { repository.categoriesAction("toggle", 5, null, null, null, null, null, null, null) }
        coVerify { repository.categoriesAction("delete", 9, null, null, null, null, null, null, null) }
    }

    @Test
    fun `action failure shows snack`() = runTest {
        coEvery { repository.categories() } returns Result.success(mapOf("rows" to emptyList<Any?>()))
        coEvery { repository.categoriesAction(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.failure(RuntimeException("action failed"))

        val vm = CategoriesViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        vm.toggle(5)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals("action failed", vm.snack.value)
        assertFalse(vm.busy.value)
        assertTrue(vm.rows.value.isEmpty())
    }
}
