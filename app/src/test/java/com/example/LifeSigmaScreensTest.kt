package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LifeSigmaDatabase
import com.example.data.local.sample.SampleDataSeeder
import com.example.data.repository.LifeSigmaRepository
import com.example.feature.blackbelt.BlackBeltScreen
import com.example.feature.blackbelt.BlackBeltViewModel
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.improve.ImproveScreen
import com.example.feature.improve.ImproveViewModel
import com.example.feature.insights.InsightsScreen
import com.example.feature.insights.InsightsViewModel
import com.example.feature.track.TrackScreen
import com.example.feature.track.TrackViewModel
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LifeSigmaScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: LifeSigmaDatabase
    private lateinit var repository: LifeSigmaRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = LifeSigmaDatabase.createInMemory(context)
        runBlocking {
            SampleDataSeeder.seedDatabase(db)
        }
        repository = LifeSigmaRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun homeScreen_rendersSuccessfully() {
        val viewModel = HomeViewModel(repository)
        composeTestRule.setContent {
            MyApplicationTheme {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToImprove = {},
                    onNavigateToTrack = {},
                    onNavigateToInsights = {},
                    onOpenBlackBelt = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("LifeSigma").assertExists()
    }

    @Test
    fun trackScreen_rendersSuccessfully() {
        val viewModel = TrackViewModel(repository)
        composeTestRule.setContent {
            MyApplicationTheme {
                TrackScreen(
                    viewModel = viewModel,
                    onOpenBlackBelt = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Progress").assertExists()
    }

    @Test
    fun improveScreen_rendersSuccessfully() {
        val viewModel = ImproveViewModel(repository)
        composeTestRule.setContent {
            MyApplicationTheme {
                ImproveScreen(
                    viewModel = viewModel,
                    onOpenBlackBelt = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("My Goals").assertExists()
    }

    @Test
    fun insightsScreen_rendersSuccessfully() {
        val viewModel = InsightsViewModel(repository)
        composeTestRule.setContent {
            MyApplicationTheme {
                InsightsScreen(
                    viewModel = viewModel,
                    onOpenBlackBelt = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Insights").assertExists()
    }

    @Test
    fun blackBeltScreen_rendersSuccessfully() {
        val viewModel = BlackBeltViewModel(repository)
        composeTestRule.setContent {
            MyApplicationTheme {
                BlackBeltScreen(
                    viewModel = viewModel,
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Aashan").assertExists()
    }
}
