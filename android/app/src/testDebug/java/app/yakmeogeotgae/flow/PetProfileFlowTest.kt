package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 반려동물 프로필과 별이 된 아이들의 화면 이동 [#64 AC-6, AC-10, AC-14, #66 AC-18] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class PetProfileFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch() {
        hilt.inject()
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScreen", "family")
        scenario = ActivityScenario.launch(intent)
        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING || appFlow().phase.value == AppPhase.MAIN }
        scenario?.onActivity { it.flow.go(LaunchDestination.MAIN) }
        waitFor("FamilyPetRow-${MockData.ID.KONGI}")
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

    private fun openKongi() {
        compose.onNodeWithTag("FamilyPetRow-${MockData.ID.KONGI}").performScrollTo().performClick()
        waitFor("PetStarRow")
    }

    @Test
    fun `프로필과 별이 된 아이들에서 시스템 뒤로 가기는 앞 화면이다 (#66 AC-18)`() {
        launch()
        openKongi()
        pressSystemBack()
        waitForGone("PetProfileScreen")

        compose.onNodeWithTag("FamilyStarRow").performScrollTo().performClick()
        waitFor("StarPetRow-${MockData.ID.CHOCO}")
        compose.onNodeWithTag("StarPetRow-${MockData.ID.CHOCO}").performClick()
        waitFor("PetNameField")
        pressSystemBack()
        waitForGone("PetProfileScreen")
        waitFor("StarPetsScreen")
        pressSystemBack()
        waitForGone("StarPetsScreen")
        waitFor("FamilyScreen")
    }

    @Test
    fun `별로 보내면 가족 탭으로 돌아와 토스트가 보이고 반려동물 줄이 없다 (#64 AC-10)`() {
        launch()
        openKongi()

        compose.onNodeWithTag("PetStarRow").performScrollTo().performClick()
        waitFor("AppDialog")
        compose.onNodeWithText("보내기").performClick()

        waitForGone("PetProfileScreen")
        waitForText("콩이를 강아지별로 보냈어요")
        waitForGone("FamilyPetRow-${MockData.ID.KONGI}")
    }

    @Test
    fun `먹는 약 줄을 누르면 약 탭의 그 약 상세를 연다 (#64 AC-6)`() {
        launch()
        openKongi()

        waitFor("PetMedRow-${MockData.ID.RX_HEART}")
        compose.onNodeWithTag("PetMedRow-${MockData.ID.RX_HEART}").performScrollTo().performClick()

        waitFor("MedicationDetailScreen")
        pressSystemBack()
        waitFor("MedicationListScreen")

        compose.onNodeWithText("가족").performClick()
        waitFor("PetProfileScreen")
    }

    @Test
    fun `저장하면 가족 탭으로 돌아온다 (#64 AC-3)`() {
        launch()
        openKongi()

        compose.onNodeWithTag("PetIcon-dog2").performClick()
        compose.onNodeWithText("저장").performClick()

        waitForGone("PetProfileScreen")
        waitFor("FamilyScreen")
    }

    @Test
    fun `늦게 온 닫기 요청은 맨 위가 그 프로필일 때만 닫는다 (#66 AC-19)`() {
        launch()
        openKongi()

        scenario?.onActivity {
            it.flow.closePetProfile(MockData.ID.BORI, pop = true, notice = null)
            it.flow.closePetProfile(MockData.ID.KONGI, pop = false, notice = PetExitNotice.Gone)
        }
        waitForText("이미 삭제된 반려동물이에요")
        waitFor("PetProfileScreen")

        scenario?.onActivity { it.flow.closePetProfile(MockData.ID.KONGI, pop = true, notice = null) }
        waitForGone("PetProfileScreen")
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
