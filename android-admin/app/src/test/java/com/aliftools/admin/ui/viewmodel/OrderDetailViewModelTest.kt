package com.aliftools.admin.ui.viewmodel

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrderDetailViewModelTest {

    private val repository = mockk<AdminRepository>()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun orderPayload(status: String = "review", message: String? = null): Map<String, Any?> = buildMap {
        put("order", mapOf("id" to 42, "status" to status, "amount" to "150.00"))
        put("canDecide", true)
        put("isOpen", status in setOf("pending", "review", "processing"))
        if (message != null) put("message", message)
    }

    @Test
    fun `load transitions to Loaded on repository success`() = runTest {
        coEvery { repository.orderDetail(42) } returns Result.success(orderPayload())

        val vm = OrderDetailViewModel(repository)
        vm.load(42)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state is OrderDetailUiState.Loaded)
        assertEquals(true, (state as OrderDetailUiState.Loaded).payload["canDecide"])
    }

    @Test
    fun `load transitions to Error on repository failure`() = runTest {
        coEvery { repository.orderDetail(99) } returns Result.failure(Exception("অর্ডার পাওয়া যায়নি"))

        val vm = OrderDetailViewModel(repository)
        vm.load(99)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state is OrderDetailUiState.Error)
        assertEquals("অর্ডার পাওয়া যায়নি", (state as OrderDetailUiState.Error).message)
    }

    @Test
    fun `approve updates uiState payload and emits snackbar`() = runTest {
        coEvery { repository.orderDetail(42) } returns Result.success(orderPayload("review"))
        coEvery {
            repository.orderAction(42, "approve", adminNote = "Verified")
        } returns Result.success(orderPayload("completed", message = "অর্ডার অনুমোদিত হয়েছে"))

        val vm = OrderDetailViewModel(repository)
        vm.load(42)
        dispatcher.scheduler.advanceUntilIdle()

        vm.approve("Verified")
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.uiState.value as OrderDetailUiState.Loaded
        val order = state.payload["order"] as Map<*, *>
        assertEquals("completed", order["status"])
        assertEquals("অর্ডার অনুমোদিত হয়েছে", vm.snack.value)

        vm.clearSnack()
        assertNull(vm.snack.value)
    }

    @Test
    fun `reject forwards status reason and note`() = runTest {
        coEvery { repository.orderDetail(42) } returns Result.success(orderPayload("review"))
        coEvery {
            repository.orderAction(
                id = 42,
                action = "reject",
                status = "cancelled",
                reason = "Invalid NID",
                adminNote = "Refunded",
            )
        } returns Result.success(orderPayload("cancelled", message = "অর্ডার বাতিল হয়েছে"))

        val vm = OrderDetailViewModel(repository)
        vm.load(42)
        dispatcher.scheduler.advanceUntilIdle()

        vm.reject("cancelled", "Invalid NID", "Refunded")
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals("অর্ডার বাতিল হয়েছে", vm.snack.value)
        coVerify(exactly = 1) {
            repository.orderAction(
                id = 42,
                action = "reject",
                status = "cancelled",
                reason = "Invalid NID",
                adminNote = "Refunded",
            )
        }
    }

    @Test
    fun `attachFile and detachFile delegate to repository`() = runTest {
        val bytes = byteArrayOf(1, 2, 3)
        coEvery { repository.orderDetail(42) } returns Result.success(orderPayload("review"))
        coEvery {
            repository.orderAttach(42, "result.pdf", "application/pdf", bytes)
        } returns Result.success(orderPayload("review", message = "ফাইল সংযুক্ত হয়েছে"))
        coEvery {
            repository.orderAction(42, "detach")
        } returns Result.success(orderPayload("review", message = "ফাইল সরানো হয়েছে"))

        val vm = OrderDetailViewModel(repository)
        vm.load(42)
        dispatcher.scheduler.advanceUntilIdle()

        vm.attachFile("result.pdf", "application/pdf", bytes)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("ফাইল সংযুক্ত হয়েছে", vm.snack.value)

        vm.detachFile()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("ফাইল সরানো হয়েছে", vm.snack.value)
    }

    @Test
    fun `actions before load are ignored safely`() = runTest {
        val vm = OrderDetailViewModel(repository)
        vm.approve("note")
        dispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { repository.orderAction(any(), any(), any(), any(), any()) }
    }
}
