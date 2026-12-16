package app.yakmeogeotgae.flow

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.medication.MedicationRepository
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.feature.medication.MedicationListAction
import app.yakmeogeotgae.feature.medication.MedicationListViewModel
import app.yakmeogeotgae.feature.medication.MedicationText
import app.yakmeogeotgae.feature.medication.PrescriptionFormAction
import app.yakmeogeotgae.feature.medication.PrescriptionFormViewModel
import app.yakmeogeotgae.feature.medication.PrescriptionMode
import app.yakmeogeotgae.feature.medication.PrescriptionScreen
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.MainScope
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.ZoneOffset

/** 저장하는 중의 시스템 뒤로 가기 [#28 AC-3] */
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class PrescriptionSubmittingBackTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `저장하는 중에는 화면이 뒤로 가기를 먹는다`() {
        val clock = Clock.fixed(MockData.designTime, ZoneOffset.UTC)
        val mock = MockApiClient(clock)
        val response = CompletableDeferred<Unit>()
        val api =
            object : ApiClient by mock {
                override suspend fun createPrescription(
                    petId: String,
                    medicationId: String,
                    draft: PrescriptionDraft,
                ): Prescription {
                    response.await()
                    return mock.createPrescription(petId, medicationId, draft)
                }
            }
        val family = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
        val text = MedicationText(compose.activity)
        val list = MedicationListViewModel(family, MedicationRepository(api), clock, text)
        compose.runOnUiThread { list.onAction(MedicationListAction.Load) }
        compose.waitUntil(TIMEOUT_MS) { list.state.value.snapshot != null }
        val viewModel =
            PrescriptionFormViewModel(list, PrescriptionMode.Add(MockData.ID.APOQUEL), FamilyRequestGate(MainScope()), text)
        compose.setContent { YakTheme { PrescriptionScreen(list, PrescriptionMode.Add(MockData.ID.APOQUEL), {}, viewModel) } }
        compose.waitForIdle()
        assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())

        compose.runOnUiThread { viewModel.onAction(PrescriptionFormAction.Submit) }
        compose.waitForIdle()
        assertTrue(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())

        response.complete(Unit)
        compose.waitUntil(TIMEOUT_MS) {
            shadowOf(Looper.getMainLooper()).idle()
            !viewModel.state.value.isSubmitting
        }
        compose.waitForIdle()
        assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
