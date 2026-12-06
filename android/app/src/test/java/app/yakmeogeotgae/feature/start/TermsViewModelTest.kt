package app.yakmeogeotgae.feature.start

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchOptionsStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TermsViewModelTest {
    private val flow = AppFlow().apply { startSignup(SocialProvider.KAKAO, "social-token") }

    private fun viewModel(options: LaunchOptions = LaunchOptions()) =
        TermsViewModel(
            LaunchOptionsStore().apply {
                this.options = options
            },
            flow,
        )

    @Test
    fun `처음에는 아무것도 체크하지 않았고 계속하기가 꺼져 있다 (#19 AC-11)`() {
        val state = viewModel().state.value

        TermsItem.entries.forEach { assertFalse(state.isAgreed(it)) }
        assertFalse(state.allAgreed)
        assertFalse(state.canContinue)
    }

    @Test
    fun `필수 3개 중 2개만 체크하면 계속하기가 꺼져 있다 (#19 AC-11, MEM-13)`() {
        val viewModel = viewModel()

        viewModel.onAction(TermsAction.Toggle(TermsItem.TERMS))
        viewModel.onAction(TermsAction.Toggle(TermsItem.PRIVACY))

        assertFalse(viewModel.state.value.canContinue)
        assertFalse(viewModel.state.value.allAgreed)
    }

    @Test
    fun `3개를 하나씩 모두 켜면 모두 동의도 켜지고 계속할 수 있다 (#19 AC-12, AC-13)`() {
        val viewModel = viewModel()

        TermsItem.entries.forEach { viewModel.onAction(TermsAction.Toggle(it)) }

        assertTrue(viewModel.state.value.allAgreed)
        assertTrue(viewModel.state.value.canContinue)
    }

    @Test
    fun `모두 동의를 누르면 3개가 켜지고 다시 누르면 모두 꺼진다 (#19 AC-12)`() {
        val viewModel = viewModel()

        viewModel.onAction(TermsAction.ToggleAll)
        TermsItem.entries.forEach { assertTrue(viewModel.state.value.isAgreed(it)) }

        viewModel.onAction(TermsAction.ToggleAll)
        TermsItem.entries.forEach { assertFalse(viewModel.state.value.isAgreed(it)) }
    }

    @Test
    fun `일부만 켜져 있을 때 모두 동의를 누르면 모두 켜진다 (#19 AC-12)`() {
        val viewModel = viewModel()
        viewModel.onAction(TermsAction.Toggle(TermsItem.AGE))

        viewModel.onAction(TermsAction.ToggleAll)

        assertTrue(viewModel.state.value.allAgreed)
    }

    @Test
    fun `켠 항목을 다시 누르면 꺼진다 (#19 AC-12)`() {
        val viewModel = viewModel()
        viewModel.onAction(TermsAction.ToggleAll)

        viewModel.onAction(TermsAction.Toggle(TermsItem.PRIVACY))

        assertFalse(viewModel.state.value.isAgreed(TermsItem.PRIVACY))
        assertFalse(viewModel.state.value.canContinue)
    }

    @Test
    fun `시안 채움 인자로 열면 모두 체크한 채로 연다`() {
        assertTrue(viewModel(LaunchOptions(fillsDesignSample = true)).state.value.allAgreed)
    }

    @Test
    fun `약관 화면이 경로에서 빠지면 가입 초안을 지운다 (#19 MEM-3)`() {
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { viewModel() } }
        ViewModelProvider.create(store, factory)[TermsViewModel::class]
        assertNotNull(flow.signupDraft)

        store.clear()

        assertNull(flow.signupDraft)
    }
}
