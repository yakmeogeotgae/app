package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class FamilyLoadViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `가족을 못 불러오면 오류고 다시 시도하면 들어간다 (#39 AC-13)`() =
        runTest(main.dispatcher) {
            val api = MockApiClient()
            val flow = AppFlow()
            val viewModel = FamilyLoadViewModel(FamilyRepository(api, InMemoryLastFamilyStore()), flow)
            api.simulateFailure(ApiError.Server)

            viewModel.onAction(FamilyLoadAction.Load)
            assertEquals(AppError.Server, viewModel.state.value.error)

            api.simulateFailure(null)
            viewModel.onAction(FamilyLoadAction.Load)
            assertNull(viewModel.state.value.error)
            assertEquals(AppPhase.MAIN, flow.phase.value)
        }
}
