package app.yakmeogeotgae.flow

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** 약 상세에서 처방 화면으로 가고 돌아오는 흐름 [#28 AC-1, AC-3] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class PrescriptionFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun openMedicationTab() {
        hilt.inject()
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java).putExtra("yakScreen", "family")
        scenario = ActivityScenario.launch(intent)
        // Robolectric은 키스토어가 없어 토큰을 저장하지 못한다. 스플래시가 목을 준비하고 로그인으로 보낸 뒤 탭 화면으로 옮긴다.
        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING || appFlow().phase.value == AppPhase.MAIN }
        scenario?.onActivity { it.flow.go(LaunchDestination.MAIN) }
        waitFor("FamilyScreen")
        compose.onNodeWithText("약").performClick()
        waitForText("관절 영양제")
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun appFlow(): AppFlow {
        lateinit var flow: AppFlow
        scenario?.onActivity { flow = it.flow }
        return flow
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForGone(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }

    private fun waitForText(text: String) =
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }

    private fun pressSystemBack() = scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    private fun openDetail(name: String) {
        compose.onNodeWithText(name).performScrollTo().performClick()
        waitFor("MedicationDetailScreen")
    }

    private fun openPrescribe(name: String) {
        openDetail(name)
        compose.onNodeWithTag("MedicationPrescribe").performScrollTo().performClick()
        waitFor("PrescriptionScreen")
    }

    @Test
    fun `처방 화면에서 시스템 뒤로 가기는 약 상세다`() {
        openPrescribe("관절 영양제")

        pressSystemBack()

        waitForGone("PrescriptionScreen")
        waitFor("MedicationDetailScreen")
    }

    @Test
    fun `걸면 약 상세로 돌아와 새 처방 줄이 있다`() {
        openPrescribe("관절 영양제")

        compose.onNodeWithTag("PrescriptionSubmit").performClick()

        waitForGone("PrescriptionScreen")
        waitForText("보리")
    }

    @Test
    fun `처방 줄에서 그만 먹이면 약 상세로 돌아와 다시 먹이기가 있다`() {
        openDetail("관절 영양제")
        compose.onNodeWithTag("PrescriptionRow").performScrollTo().performClick()
        waitFor("PrescriptionScreen")

        compose.onNodeWithTag("PrescriptionEnd").performScrollTo().performClick()
        waitForText("끝내기")
        compose.onNodeWithText("끝내기").performClick()

        waitForGone("PrescriptionScreen")
        waitForText("다시 먹이기")
    }

    @Test
    fun `먹는 중인 칩의 처방 보기는 D6이고 뒤로 가면 약 상세다`() {
        openPrescribe("관절 영양제")

        compose.onNodeWithText("콩이 · 이미 먹는 중").performClick()
        waitForText("처방 보기")
        compose.onNodeWithText("처방 보기").performClick()

        waitForText("콩이 · 관절 영양제")
        pressSystemBack()
        waitForGone("PrescriptionScreen")
        waitFor("MedicationDetailScreen")
    }

    @Test
    fun `등록하고 걸기는 처방 화면을 열고 뒤로 가면 새 약의 상세다`() {
        compose.onNodeWithTag("MedicationAdd").performClick()
        waitFor("AddMedicationScreen")
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("MedicationNameField"))).performTextInput("유산균")

        compose.onNodeWithTag("MedicationSavePrescribe").performClick()

        waitForText("유산균 걸기")
        pressSystemBack()
        waitForGone("PrescriptionScreen")
        waitFor("MedicationDetailScreen")
    }

    @Test
    fun `시각 시트의 뒤로 가기는 시트만 닫고 다이얼로그는 닫지 않는다`() {
        openDetail("관절 영양제")
        compose.onNodeWithTag("PrescriptionRow").performScrollTo().performClick()
        waitFor("PrescriptionScreen")

        compose.onNodeWithTag("PrescriptionAddTime").performScrollTo().performClick()
        waitFor("PrescriptionTimeConfirm")
        pressDialogBack()
        waitForGone("PrescriptionTimeConfirm")
        waitFor("PrescriptionScreen")

        compose.onNodeWithTag("PrescriptionEnd").performScrollTo().performClick()
        waitForText("끝내기")
        pressDialogBack()
        compose.onNodeWithText("끝내기").assertExists()
        waitFor("PrescriptionScreen")
    }

    @Test
    fun `끝낸 처방은 토스트의 되돌리기로 다시 먹인다`() {
        openDetail("관절 영양제")
        compose.onNodeWithTag("PrescriptionRow").performScrollTo().performClick()
        waitFor("PrescriptionScreen")
        compose.onNodeWithTag("PrescriptionEnd").performScrollTo().performClick()
        waitForText("끝내기")

        // 토스트의 5초 막대를 다 돌리면 토스트가 사라지므로 시계를 직접 넘긴다.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("끝내기").performClick()
        advanceUntil { compose.onAllNodes(hasText("되돌리기")).fetchSemanticsNodes().isNotEmpty() }
        // 아래에서 올라오는 동안에는 누를 수 없어 다 올라온 뒤에 누른다.
        compose.mainClock.advanceTimeBy(TOAST_SETTLE_MS)
        compose.onNodeWithText("되돌리기").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.autoAdvance = true

        waitFor("PrescriptionRow")
    }

    private fun advanceUntil(condition: () -> Boolean) {
        repeat(MAX_STEPS) {
            if (condition()) return
            compose.mainClock.advanceTimeBy(STEP_MS)
            shadowOf(Looper.getMainLooper()).idle()
        }
        check(condition())
    }

    @Test
    fun `끝난 처방의 다시 먹이기 시트에서 확인하면 먹이는 중이 된다`() {
        endJointPrescription()

        compose.onNodeWithText("다시 먹이기").performScrollTo().performClick()
        waitFor("PrescriptionRestartConfirm")
        compose.onNodeWithTag("PrescriptionRestartConfirm").performClick()

        waitForGone("PrescriptionRestartConfirm")
        waitFor("PrescriptionRow")
    }

    @Test
    fun `양을 눌러 적으면 줄의 양이 바뀐다`() {
        openPrescribe("관절 영양제")

        compose.onNodeWithText("1개").performClick()
        waitFor("PrescriptionAmountField")
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("PrescriptionAmountField"))).performTextReplacement("3")
        compose.onNodeWithText("확인").performClick()

        waitForText("3개")
    }

    private fun endJointPrescription() {
        openDetail("관절 영양제")
        compose.onNodeWithTag("PrescriptionRow").performScrollTo().performClick()
        waitFor("PrescriptionScreen")
        compose.onNodeWithTag("PrescriptionEnd").performScrollTo().performClick()
        waitForText("끝내기")
        compose.onNodeWithText("끝내기").performClick()
        waitForGone("PrescriptionScreen")
        waitForText("다시 먹이기")
    }

    /** 시트와 다이얼로그는 따로 뜨는 창이라 그 창의 뒤로 가기를 누른다. */
    private fun pressDialogBack() {
        compose.waitForIdle()
        scenario?.onActivity { ShadowDialog.getLatestDialog().onBackPressed() }
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val STEP_MS = 50L
        const val TOAST_SETTLE_MS = 1_000L
        const val MAX_STEPS = 60
    }
}
