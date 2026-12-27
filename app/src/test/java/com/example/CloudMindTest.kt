package com.example

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CloudMindDatabase
import com.example.data.CurriculumRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudMindTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var database: CloudMindDatabase
    private lateinit var repository: CurriculumRepository
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: CloudMindViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directExecutor = Executor { runnable -> runnable.run() }
        database = Room.inMemoryDatabaseBuilder(context, CloudMindDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
        repository = CurriculumRepository(database.curriculumDao())
        viewModel = CloudMindViewModel(repository)
        viewModelStore = ViewModelStore().apply {
            put("cloudmind", viewModel)
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        testDispatcher.scheduler.advanceUntilIdle()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun testCurriculumLoadedAndSeededInRoom() = runTest(testDispatcher) {
        advanceUntilIdle()
        val curriculum = viewModel.curriculum.value
        assertEquals(6, curriculum.size)
        assertEquals("Foundations, Cloud Setup & S3 Pipelines", curriculum[0].theme)
        assertEquals(12, curriculum.sumOf { it.sessions.size })
        assertEquals(12, database.curriculumDao().getModuleCount())
    }

    @Test
    fun testQuizInitialState() = runTest(testDispatcher) {
        advanceUntilIdle()
        val questions = viewModel.quizQuestions.value
        assertEquals(5, questions.size)
        assertEquals(0, viewModel.currentQuizIndex.value)
        assertEquals(0, viewModel.quizScore.value)
        assertFalse(viewModel.quizIsSubmitted.value)
    }

    @Test
    fun testQuizSubmissionCorrect() = runTest(testDispatcher) {
        advanceUntilIdle()
        val currentQuestion = viewModel.quizQuestions.value[0]
        viewModel.selectQuizAnswer(currentQuestion.correctAnswerIndex)
        viewModel.submitQuizAnswer()

        assertTrue(viewModel.quizIsSubmitted.value)
        assertEquals(1, viewModel.quizScore.value)
    }

    @Test
    fun testToggleSessionCompletionPersistsInRoom() = runTest(testDispatcher) {
        advanceUntilIdle()
        val initialStatus = viewModel.curriculum.value[0].sessions[0].isCompleted
        assertFalse(initialStatus)

        viewModel.toggleSessionCompletion(0, 0)
        advanceUntilIdle()

        val updatedModule = viewModel.curriculum.value[0].sessions[0]
        assertTrue(updatedModule.isCompleted)
        assertNotNull(updatedModule.completedAt)
        assertEquals(1, viewModel.completedModuleCount.value)

        // Verify persisted in Room DAO directly
        val storedEntity = database.curriculumDao().getModuleById("w1s1")
        assertNotNull(storedEntity)
        assertTrue(storedEntity!!.isCompleted)
        assertNotNull(storedEntity.completedAt)
    }

    @Test
    fun testToggleAndResetModuleCompletionById() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.setModuleCompletion("w3s2", true)
        viewModel.toggleModuleCompletion("w4s1")
        advanceUntilIdle()

        assertEquals(2, viewModel.completedModuleCount.value)

        val persisted = repository.curriculum.first()
        assertTrue(persisted[2].sessions[1].isCompleted)
        assertTrue(persisted[3].sessions[0].isCompleted)

        viewModel.resetCurriculumProgress()
        advanceUntilIdle()

        assertEquals(0, viewModel.completedModuleCount.value)
        val afterReset = database.curriculumDao().getModuleById("w3s2")
        assertFalse(afterReset!!.isCompleted)
        assertNull(afterReset.completedAt)
    }

    @Test
    fun testArchNodeDetails() {
        val node1 = getArchNodeDetails("node1")
        assertNotNull(node1)
        assertTrue(node1.title.contains("AWS S3"))
    }
}
