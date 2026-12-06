package com.aliftools.admin.ui.viewmodel

import com.aliftools.admin.data.model.AdminOrder
import com.aliftools.admin.data.model.PagedResponse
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrdersViewModelTest {

    private val repository = mockk<AdminRepository>()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `default load uses all scope`() = runTest {
        coEvery { repository.orders(page = 1, query = null, scope = "all") } returns Result.success(
            PagedResponse(rows = emptyList<AdminOrder>(), total = 0, page = 1, perPage = 20),
        )

        val vm = OrdersViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 1) { repository.orders(page = 1, query = null, scope = "all") }
        assertEquals("all", vm.state.value.filter.ifBlank { "all" })
    }

    @Test
    fun `selected scope is forwarded to repository`() = runTest {
        coEvery { repository.orders(page = any(), query = any(), scope = any()) } returns Result.success(
            PagedResponse(rows = emptyList<AdminOrder>(), total = 0, page = 1, perPage = 20),
        )

        val vm = OrdersViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()
        vm.onFilterChange("mine")
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { repository.orders(page = 1, query = null, scope = "mine") }
    }
}
