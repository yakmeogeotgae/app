package app.yakmeogeotgae

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.feature.family.PetProfileAction
import app.yakmeogeotgae.feature.family.PetProfileDialog
import app.yakmeogeotgae.feature.family.PetProfileDialogHost
import app.yakmeogeotgae.feature.family.PetProfileUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** `저장하지 못했어요`의 `다시 시도`(#161). */
@RunWith(RobolectricTestRunner::class)
class SaveFailureDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `다시 시도가 같은 프레임에 다시 실패해도 버튼을 받는다 (#161)`() {
        var shows by mutableStateOf(true)
        var retries = 0
        compose.setContent {
            YakTheme(darkTheme = false) {
                SaveFailureDialog(
                    shows = shows,
                    onDismiss = { shows = false },
                    onRetry = {
                        retries++
                        shows = true
                    },
                )
            }
        }

        retryTwice()

        assertEquals(2, retries)
    }

    @Test
    fun `반려동물 프로필도 다시 시도가 같은 프레임에 다시 실패하면 버튼을 받는다 (#161)`() {
        val failed =
            PetProfileUiState(
                familyName = "콩이네",
                loadState = LoadState.LOADED,
                pet = Pet("pet", "family", PetSpecies.DOG, "콩이", "dog1", starredAt = null),
                dialog = PetProfileDialog.SAVE_FAILURE,
            )
        var state by mutableStateOf(failed)
        var retries = 0
        compose.setContent {
            YakTheme(darkTheme = false) {
                PetProfileDialogHost(state) { action ->
                    when (action) {
                        PetProfileAction.DismissDialog -> state = state.copy(dialog = null)
                        PetProfileAction.RetrySave -> {
                            retries++
                            state = failed
                        }
                        else -> Unit
                    }
                }
            }
        }

        retryTwice()

        assertEquals(2, retries)
    }

    private fun retryTwice() {
        repeat(2) {
            compose.onNodeWithText("다시 시도").performClick()
            compose.waitForIdle()
        }
    }
}
