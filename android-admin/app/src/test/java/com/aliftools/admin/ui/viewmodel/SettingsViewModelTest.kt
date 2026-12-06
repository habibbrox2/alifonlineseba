package com.aliftools.admin.ui.viewmodel

import com.aliftools.admin.data.repository.AdminRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val repository = mockk<AdminRepository>()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun loaded(vm: SettingsViewModel): SettingsViewModel.UiState.Loaded =
        vm.uiState.value as SettingsViewModel.UiState.Loaded

    @Test
    fun `freshly loaded settings are not dirty`() = runTest {
        coEvery { repository.settings() } returns Result.success(mapOf("site_tagline" to "a"))

        val vm = SettingsViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(loaded(vm).dirtyKeys.isEmpty())
    }

    @Test
    fun `changing a value marks exactly that key dirty`() = runTest {
        coEvery { repository.settings() } returns Result.success(
            mapOf("site_tagline" to "a", "contact_email" to "b"),
        )

        val vm = SettingsViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()
        vm.onValueChange("site_tagline", "changed")

        assertEquals(setOf("site_tagline"), loaded(vm).dirtyKeys)
    }

    @Test
    fun `save posts the edited map and reloads the canonical one`() = runTest {
        coEvery { repository.settings() } returnsMany listOf(
            Result.success(mapOf("topup_min_amount" to "10")),
            Result.success(mapOf("topup_min_amount" to "10.00")),
        )
        coEvery { repository.saveSettings(any()) } returns Result.success(Unit)

        val vm = SettingsViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()
        vm.onValueChange("topup_min_amount", "10")
        vm.save()
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { repository.saveSettings(mapOf("topup_min_amount" to "10")) }
        assertEquals("10.00", loaded(vm).values["topup_min_amount"])
        assertTrue(loaded(vm).dirtyKeys.isEmpty())
    }

    @Test
    fun `failed save keeps the edits dirty`() = runTest {
        coEvery { repository.settings() } returns Result.success(mapOf("site_tagline" to "a"))
        coEvery { repository.saveSettings(any()) } returns Result.failure(Exception("boom"))

        val vm = SettingsViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()
        vm.onValueChange("site_tagline", "b")
        vm.save()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(setOf("site_tagline"), loaded(vm).dirtyKeys)
        assertEquals("b", loaded(vm).values["site_tagline"])
    }
}
