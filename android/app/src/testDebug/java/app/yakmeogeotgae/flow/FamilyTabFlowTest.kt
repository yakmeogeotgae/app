package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/** 가족 탭에서 쌓는 화면, 시스템 뒤로 가기, 다시 불러오기 [#35 AC-1, AC-19, AC-21, AC-22, AC-24] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class FamilyTabFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject lateinit var api: MockApiClient

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch(screen: String = "family") {
        hilt.inject()
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScreen", screen)
        scenario = ActivityScenario.launch(intent)
        // Robolectric은 키스토어가 없어 토큰을 저장하지 못한다. 스플래시가 목을 준비하고 로그인으로 보낸 뒤 탭 화면으로 옮긴다.
        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING || appFlow().phase.value == AppPhase.MAIN }
        scenario?.onActivity { it.flow.go(LaunchDestination.MAIN) }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForGone(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }

    private fun waitForText(text: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun appFlow(): AppFlow {
        lateinit var flow: AppFlow
        scenario?.onActivity { flow = it.flow }
        return flow
    }

    private fun pressSystemBack() = scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun `가족 탭의 가족 이름을 누르면 가족 바꾸기 시트가 열린다 (#35 AC-1)`() {
        launch()
        waitFor("FamilyScreen")

        compose.onNodeWithTag("FamilyTabName").performClick()

        waitFor("FamilySwitchSheet")
    }

    @Test
    fun `+ 등록으로 반려동물을 등록하면 가족 탭으로 돌아와 새 줄이 있다 (#35 AC-19)`() {
        launch()
        waitFor("FamilyPetAdd")

        compose.onNodeWithTag("FamilyPetAdd").performScrollTo().performClick()
        waitFor("PetRegisterBack")
        compose.onNodeWithTag("PetIcon-dog2").performClick()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("PetNameField"))).performTextInput("두부")
        compose.onNodeWithTag("PetRegisterSubmit").performClick()

        waitForGone("PetRegisterScreen")
        waitFor("FamilyScreen")
        waitForText("두부")
    }

    @Test
    fun `반려동물 등록과 내보낸 사람에서 시스템 뒤로 가기는 가족 탭이다 (#35 AC-19, AC-21)`() {
        launch()
        waitFor("FamilyPetAdd")

        compose.onNodeWithTag("FamilyPetAdd").performScrollTo().performClick()
        waitFor("PetRegisterScreen")
        pressSystemBack()
        waitForGone("PetRegisterScreen")
        waitFor("FamilyBlockedRow")

        compose.onNodeWithTag("FamilyBlockedRow").performScrollTo().performClick()
        waitFor("BlockedScreen")
        pressSystemBack()
        waitForGone("BlockedScreen")
        waitFor("FamilyScreen")
    }

    @Test
    fun `내보낸 사람에서 돌아오면 다시 불러와 바뀐 구성원이 보인다 (#35 AC-24)`() {
        launch()
        waitFor("FamilyBlockedRow")
        compose.onNodeWithTag("FamilyBlockedRow").performScrollTo().performClick()
        waitFor("BlockedScreen")

        runTest { api.removeMember(MockData.ID.FAMILY, MockData.ID.DAD) }
        pressSystemBack()

        waitForText("구성원 3명")
    }

    @Test
    fun `앱이 다시 앞으로 오면 가족 탭을 다시 불러온다 (#35 AC-24)`() {
        launch()
        waitForText("구성원 4명")

        runTest { api.removeMember(MockData.ID.FAMILY, MockData.ID.DAD) }
        scenario?.moveToState(Lifecycle.State.CREATED)
        scenario?.moveToState(Lifecycle.State.RESUMED)

        waitForText("구성원 3명")
    }

    @Test
    fun `가족장이 아니게 된 뒤 차단을 풀면 가족 탭으로 돌아가 가족장 토스트를 띄운다 (#35 AC-22)`() {
        launch("blocked")
        waitFor("BlockedUnban-${MockData.ID.MINSU}")

        runTest { api.switchMember(MockData.ID.MOM) }
        compose.onNodeWithTag("BlockedUnban-${MockData.ID.MINSU}").performClick()
        waitForText("민수의 차단을 풀까요?")
        compose.onAllNodes(hasText("차단 풀기")).onLast().performClick()

        waitForGone("BlockedScreen")
        waitForText("가족장만 할 수 있어요")
        waitFor("InviteMemberNote")
    }

    @Test
    fun `늦게 온 내보낸 사람의 403은 그새 연 반려동물 등록을 닫지 않는다 (#116)`() {
        launch()
        waitFor("FamilyPetAdd")
        compose.onNodeWithTag("FamilyPetAdd").performScrollTo().performClick()
        waitFor("PetRegisterScreen")

        scenario?.onActivity { it.flow.blockedForbidden() }
        compose.waitForIdle()

        compose.onNodeWithTag("PetRegisterScreen").assertExists()
    }

    @Test
    fun `늦게 끝난 반려동물 등록은 그새 연 내보낸 사람을 닫지 않는다 (#116)`() {
        launch("blocked")
        waitFor("BlockedScreen")

        scenario?.onActivity { it.flow.petRegisteredFromFamilyTab() }
        compose.waitForIdle()

        compose.onNodeWithTag("BlockedScreen").assertExists()
    }

    @Test
    fun `가족을 바꾸면 가족 탭에 쌓은 화면이 사라진다 (#35 AC-24)`() {
        launch("blocked")
        waitFor("BlockedScreen")

        scenario?.onActivity { it.flow.openFamilySwitch() }
        waitFor("FamilySwitchRow-${MockData.ID.STUDIO}")
        compose.onNodeWithTag("FamilySwitchRow-${MockData.ID.STUDIO}").performClick()

        compose.waitUntil(TIMEOUT_MS) { appFlow().currentFamily.value?.id == MockData.ID.STUDIO }
        waitForGone("BlockedScreen")
        waitFor("TodayScreen")
        // 새 가족의 가족 탭을 열면 그 가족을 불러온다. 자취방은 2명이고 가족장이 엄마다.
        compose.onNodeWithText("가족").performClick()
        waitForText("구성원 2명")
        waitFor("InviteMemberNote")
    }

    private fun openRename() {
        launch()
        waitFor("FamilyRenameRow")
        compose.onNodeWithTag("FamilyRenameRow").performScrollTo().performClick()
        waitFor("FamilyRenameScreen")
    }

    private fun typeName(name: String) =
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("FamilyRenameField"))).performTextReplacement(name)

    @Test
    fun `이름을 저장하면 가족 탭으로 돌아오고 가족 탭과 오늘에 새 이름이 있다 (#65 AC-3)`() {
        openRename()

        typeName("콩이 집")
        compose.onNodeWithTag("FamilyRenameSubmit").performClick()

        waitForGone("FamilyRenameScreen")
        waitForText("콩이 집")
        compose.onNodeWithText("오늘").performClick()
        waitFor("TodayScreen")
        waitForText("콩이 집")
    }

    @Test
    fun `이름 바꾸기에서 시스템 뒤로 가기는 가족 탭이다 (#67 AC-10)`() {
        openRename()

        pressSystemBack()

        waitForGone("FamilyRenameScreen")
        waitFor("FamilyScreen")
    }

    @Test
    fun `저장이 403이면 가족 탭으로 돌아와 가족장 토스트를 띄운다 (#65 AC-4)`() {
        openRename()
        runTest { api.switchMember(MockData.ID.MOM) }

        typeName("콩이 집")
        compose.onNodeWithTag("FamilyRenameSubmit").performClick()

        waitForGone("FamilyRenameScreen")
        waitForText("가족장만 할 수 있어요")
        waitFor("InviteMemberNote")
    }

    private fun deleteAloneFamily() {
        waitFor("FamilyDeleteRow")
        waitForText("구성원 1명")
        compose.onNodeWithTag("FamilyDeleteRow").performScrollTo().performClick()
        waitForText("콩이네를 삭제할까요?")
        compose.onNodeWithText("삭제").performClick()
    }

    @Test
    fun `가족을 삭제하고 남은 가족이 있으면 그 가족의 오늘 화면이다 (#65 AC-7)`() {
        launch("familyNew")

        deleteAloneFamily()

        compose.waitUntil(TIMEOUT_MS) {
            appFlow()
                .currentFamily.value
                ?.id
                .let { it != null && it != MockData.ID.FAMILY }
        }
        waitFor("TodayScreen")
    }

    @Test
    fun `가족을 삭제하고 남은 가족이 없으면 가족 시작이다 (#65 AC-7, FAM-19)`() {
        launch("familyNew")
        waitForText("구성원 1명")
        runTest {
            api.families().filter { it.id != MockData.ID.FAMILY }.forEach { other ->
                api.switchMember(other.leaderId)
                api.removeMember(other.id, MockData.ID.TAEPUNG)
                api.switchMember(MockData.ID.TAEPUNG)
            }
        }

        deleteAloneFamily()

        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.FAMILY_START }
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
