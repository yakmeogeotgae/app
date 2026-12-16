package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/** 가족 시작 → 만들기·참여 → 오늘, 가족 바꾸기, 뒤로 가기 [#20 AC-2, AC-8, AC-14, AC-20, AC-28, AC-34, AC-35] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class FamilyFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject lateinit var api: MockApiClient

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch(screen: String) {
        hilt.inject()
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScreen", screen)
        scenario = ActivityScenario.launch(intent)
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForText(text: String) =
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }

    private fun field(tag: String): SemanticsNodeInteraction = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))

    private fun appFlow(): AppFlow {
        lateinit var flow: AppFlow
        scenario?.onActivity { flow = it.flow }
        return flow
    }

    private fun pressSystemBack() = scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun `가족 시작에서 새 가족을 만들고 반려동물을 등록하면 그 가족의 오늘 화면이다 (#20 AC-8, AC-14)`() {
        launch("familyStart")
        waitFor("FamilyStartScreen")

        compose.onNodeWithTag("FamilyStartCreate").performClick()
        waitFor("FamilyNameScreen")
        field("FamilyNameField").performTextInput("우리 집")
        compose.onNodeWithTag("FamilyNameSubmit").performClick()

        waitFor("PetRegisterScreen")
        compose.onNodeWithTag("PetIcon-dog1").performClick()
        field("PetNameField").performTextInput("두부")
        compose.onNodeWithTag("PetRegisterSubmit").performClick()

        waitFor("TodayScreen")
        compose.onNodeWithText("우리 집").assertExists()
    }

    @Test
    fun `초대 코드 6자리를 넣으면 참여 확인이고 참여하면 그 가족의 오늘 화면과 토스트다 (#20 AC-20, AC-28)`() {
        launch("familyStart")
        waitFor("FamilyStartScreen")

        compose.onNodeWithTag("FamilyStartJoin").performClick()
        waitFor("JoinCodeScreen")
        field("JoinCodeInput").performTextInput(MockData.Code.PARENTS.lowercase())

        waitFor("JoinConfirmScreen")
        compose.onNodeWithText("본가").assertExists()
        compose.onNodeWithTag("JoinConfirmSubmit").performClick()

        waitFor("TodayScreen")
        compose.onNodeWithTag("TodayFamilyName").assertExists()
        waitForText("본가에 참여했어요")
    }

    @Test
    fun `가족 바꾸기 시트에서 코드로 참여해도 참여 토스트가 남는다 (#20 AC-28)`() {
        launch("familySwitch")
        waitFor("FamilySwitchSheet")

        compose.onNodeWithTag("FamilySwitchJoin").performClick()
        waitFor("JoinCodeScreen")
        field("JoinCodeInput").performTextInput(MockData.Code.PARENTS.lowercase())
        waitFor("JoinConfirmScreen")
        compose.onNodeWithTag("JoinConfirmSubmit").performClick()

        compose.waitUntil(TIMEOUT_MS) { appFlow().currentFamily.value?.id == MockData.ID.PARENTS }
        waitFor("TodayScreen")
        waitForText("본가에 참여했어요")
    }

    @Test
    fun `가족 이름에서 시스템 뒤로 가기는 가족 시작으로 가고 가족 시작에서는 앱을 닫는다 (#20 AC-2)`() {
        launch("familyName")
        waitFor("FamilyNameScreen")

        pressSystemBack()
        waitFor("FamilyStartScreen")
        pressSystemBack()

        var finishing = false
        scenario?.onActivity { finishing = it.isFinishing }
        assertTrue(finishing)
    }

    @Test
    fun `가족 바꾸기 시트에서 다른 가족을 고르면 그 가족의 오늘 화면이다 (#20 AC-34)`() {
        launch("familySwitch")
        waitFor("FamilySwitchSheet")

        compose.onNodeWithTag("FamilySwitchRow-${MockData.ID.STUDIO}").performClick()

        compose.waitUntil(TIMEOUT_MS) { appFlow().currentFamily.value?.id == MockData.ID.STUDIO }
        waitForText("자취방")
        assertEquals(false, appFlow().showsFamilySwitch.value)
    }

    @Test
    fun `시트에서 코드로 참여를 열고 첫 화면에서 뒤로 가면 흐름이 닫히고 탭 화면이다 (#20 AC-35)`() {
        launch("familySwitch")
        waitFor("FamilySwitchSheet")

        compose.onNodeWithTag("FamilySwitchJoin").performClick()
        waitFor("JoinCodeScreen")
        assertEquals(FamilyEntry.JOIN, appFlow().familyCover.value)

        pressSystemBack()

        compose.waitUntil(TIMEOUT_MS) { appFlow().familyCover.value == null }
        assertNull(appFlow().familyCover.value)
        waitFor("TodayScreen")
    }

    @Test
    fun `참여 확인에서 다른 코드 입력하기를 누르면 빈 초대 코드 화면이다 (#20 AC-29)`() {
        launch("joinConfirm")
        waitFor("JoinConfirmScreen")

        compose.onNodeWithTag("JoinConfirmOther").performClick()

        waitFor("JoinCodeScreen")
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag("JoinConfirmScreen")).fetchSemanticsNodes().isEmpty() }
        assertEquals("", field("JoinCodeInput").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun `가족 이름에서 화면 위 뒤로 버튼은 가족 시작으로 간다 (#20 AC-2)`() {
        launch("familyName")
        waitFor("FamilyNameScreen")

        compose.onNodeWithContentDescription("뒤로").performClick()

        waitFor("FamilyStartScreen")
    }

    @Test
    fun `참여가 차단으로 거절되면 초대 코드 화면으로 돌아가 차단 문구를 보여 준다 (#20 AC-30)`() {
        launch("joinConfirm")
        waitFor("JoinConfirmScreen")
        runTest { api.simulateRemoval(MockData.ID.PARENTS) }

        compose.onNodeWithTag("JoinConfirmSubmit").performClick()

        waitFor("JoinCodeScreen")
        waitForText("이 가족에 참여할 수 없어요. 가족장에게 확인해 주세요.")
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
