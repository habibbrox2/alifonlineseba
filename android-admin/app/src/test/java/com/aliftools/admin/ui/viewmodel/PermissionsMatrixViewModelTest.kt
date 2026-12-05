package com.aliftools.admin.ui.viewmodel

import com.aliftools.admin.data.repository.AdminRepository
import io.mockk.coEvery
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
class PermissionsMatrixViewModelTest {

    private val repository = mockk<AdminRepository>()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `load success parses matrix ranks and categories`() = runTest {
        coEvery { repository.permissionsMatrix() } returns Result.success(
            mapOf(
                "matrix" to mapOf(
                    "admin" to mapOf(
                        "users" to mapOf("create" to true, "read" to false),
                    ),
                ),
                "ranks" to mapOf("superadmin" to 1000, "admin" to "500", "staff" to 250),
                "categories" to mapOf("users" to "ইউজার", "services" to "সার্ভিস"),
            ),
        )

        val vm = PermissionsMatrixViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state is PermissionsMatrixUiState.Success)
        val data = (state as PermissionsMatrixUiState.Success).data
        assertEquals(mapOf("create" to true, "read" to false), data.matrix["admin"]?.get("users"))
        assertEquals(mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250), data.ranks)
        assertEquals(mapOf("users" to "ইউজার", "services" to "সার্ভিস"), data.categories)
    }

    @Test
    fun `granted accepts true boolean, numeric 1, string true, string 1`() = runTest {
        coEvery { repository.permissionsMatrix() } returns Result.success(
            mapOf(
                "matrix" to mapOf(
                    "admin" to mapOf(
                        "users" to mapOf(
                            "boolTrue" to true,
                            "numericOne" to 1,
                            "stringTrue" to "true",
                            "stringOne" to "1",
                        ),
                    ),
                ),
            ),
        )

        val vm = PermissionsMatrixViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val actions = (vm.state.value as PermissionsMatrixUiState.Success).data.matrix["admin"]!!.getValue("users")
        assertTrue(actions.getValue("boolTrue"))
        assertTrue(actions.getValue("numericOne"))
        assertTrue(actions.getValue("stringTrue"))
        assertTrue(actions.getValue("stringOne"))
    }

    @Test
    fun `granted rejects everything else`() = runTest {
        coEvery { repository.permissionsMatrix() } returns Result.success(
            mapOf(
                "matrix" to mapOf(
                    "admin" to mapOf(
                        "users" to mapOf(
                            "boolFalse" to false,
                            "numericZero" to 0,
                            "stringFalse" to "false",
                            "stringZero" to "0",
                            "stringTrueWrongCase" to "TRUE",
                            "stringOneWrongCase" to "1 ",
                            "nullValue" to null,
                            "otherString" to "yes",
                            "otherNumber" to 2,
                        ),
                    ),
                ),
            ),
        )

        val vm = PermissionsMatrixViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val actions = (vm.state.value as PermissionsMatrixUiState.Success).data.matrix["admin"]!!.getValue("users")
        actions.forEach { (action, granted) -> assertFalse("$action should not be granted", granted) }
        assertEquals(9, actions.size)
    }

    @Test
    fun `malformed matrix entries are dropped`() = runTest {
        coEvery { repository.permissionsMatrix() } returns Result.success(
            mapOf(
                "matrix" to mapOf(
                    "admin" to mapOf(
                        "users" to mapOf("create" to true, "junk" to 123),
                        "notAMap" to "nope",
                        123 to mapOf("create" to true), // non-string category key
                    ),
                    "notAMapRole" to "nope",
                    456 to mapOf("users" to mapOf("create" to true)), // non-string role key
                ),
                "ranks" to "nope",
                "categories" to listOf("nope"),
            ),
        )

        val vm = PermissionsMatrixViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val data = (vm.state.value as PermissionsMatrixUiState.Success).data
        val users = data.matrix.getValue("admin").getValue("users")
        assertEquals(mapOf("create" to true, "junk" to false), users)
        assertEquals(1, data.matrix.getValue("admin").size)
        assertEquals(1, data.matrix.size)
        assertEquals(emptyMap<String, Int>(), data.ranks)
        assertEquals(emptyMap<String, String>(), data.categories)
    }

    @Test
    fun `load failure surfaces error state`() = runTest {
        coEvery { repository.permissionsMatrix() } returns Result.failure(RuntimeException("boom"))

        val vm = PermissionsMatrixViewModel(repository)
        dispatcher.scheduler.advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state is PermissionsMatrixUiState.Error)
        assertEquals("boom", (state as PermissionsMatrixUiState.Error).message)
    }
}
