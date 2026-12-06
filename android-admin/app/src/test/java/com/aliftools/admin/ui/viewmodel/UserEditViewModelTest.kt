package com.aliftools.admin.ui.viewmodel

import com.aliftools.admin.data.api.UserEditEnvelope
import com.aliftools.admin.data.model.User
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
class UserEditViewModelTest {

    private val repository = mockk<AdminRepository>()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun sampleUser(fullName: String = "Rahim Uddin") = User(
        id = 7,
        username = "rahim",
        phone = "01711111111",
        email = "rahim@example.com",
        role = "user",
        balance = "250.00",
        status = "active",
        fullName = fullName,
        dateOfBirth = "1995-10-06",
    )

    @Test
    fun `load populates user and birthDateDisplay`() = runTest {
        coEvery { repository.userDetail(7) } returns Result.success(
            UserEditEnvelope(user = sampleUser(), birthDateDisplay = "06-10-1995"),
        )

        val vm = UserEditViewModel(repository)
        vm.load(7)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state is UserEditUiState.Loaded)
        state as UserEditUiState.Loaded
        assertEquals("rahim", state.user.username)
        assertEquals("06-10-1995", state.birthDateDisplay)
    }

    @Test
    fun `load surfaces error state on failure`() = runTest {
        coEvery { repository.userDetail(7) } returns Result.failure(Exception("ইউজার পাওয়া যায়নি"))

        val vm = UserEditViewModel(repository)
        vm.load(7)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state is UserEditUiState.Error)
        assertEquals("ইউজার পাওয়া যায়নি", (state as UserEditUiState.Error).message)
    }

    @Test
    fun `save trims fields updates state emits snack and sets saved flag`() = runTest {
        coEvery { repository.userDetail(7) } returns Result.success(
            UserEditEnvelope(user = sampleUser(), birthDateDisplay = "06-10-1995"),
        )
        coEvery {
            repository.userEditSave(
                id = 7,
                fullName = "Karim Mia",
                username = "karim",
                phone = "01812345678",
                email = "karim@example.com",
                dateOfBirth = "01-01-1996",
            )
        } returns Result.success(
            UserEditEnvelope(
                user = sampleUser("Karim Mia").copy(username = "karim", phone = "01812345678"),
                birthDateDisplay = "01-01-1996",
                message = "ইউজারের তথ্য আপডেট হয়েছে।",
            ),
        )

        val vm = UserEditViewModel(repository)
        vm.load(7)
        dispatcher.scheduler.advanceUntilIdle()

        vm.save(" Karim Mia ", " karim ", " 01812345678 ", " karim@example.com ", " 01-01-1996 ")
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(vm.saved.value)
        assertEquals("ইউজারের তথ্য আপডেট হয়েছে।", vm.snack.value)
        val loaded = vm.uiState.value as UserEditUiState.Loaded
        assertEquals("karim", loaded.user.username)
        assertEquals("01-01-1996", loaded.birthDateDisplay)

        vm.consumeSaved()
        assertFalse(vm.saved.value)
    }

    @Test
    fun `save failure keeps saved false and shows snackbar`() = runTest {
        coEvery { repository.userDetail(7) } returns Result.success(
            UserEditEnvelope(user = sampleUser(), birthDateDisplay = "06-10-1995"),
        )
        coEvery {
            repository.userEditSave(7, any(), any(), any(), any(), any())
        } returns Result.failure(Exception("এই ইউজারনেম আগে থেকেই আছে।"))

        val vm = UserEditViewModel(repository)
        vm.load(7)
        dispatcher.scheduler.advanceUntilIdle()

        vm.save("Rahim", "existing", "01711111111", "", "06-10-1995")
        dispatcher.scheduler.advanceUntilIdle()

        assertFalse(vm.saved.value)
        assertEquals("এই ইউজারনেম আগে থেকেই আছে।", vm.snack.value)
    }

    @Test
    fun `save before load does not invoke repository`() = runTest {
        val vm = UserEditViewModel(repository)
        vm.save("A", "b", "01711111111", "", "")
        dispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { repository.userEditSave(any(), any(), any(), any(), any(), any()) }
    }
}
