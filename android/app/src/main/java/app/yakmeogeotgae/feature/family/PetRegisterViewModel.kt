package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.pet.PetRegisterOutcome
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.domain.Josa
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.pet.PetIcons
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.launch.LaunchOptionsStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 반려동물 이름 칸 아래의 빨간 문구. 같은 이름이 형식 오류보다 먼저다(10-exceptions 3절). */
sealed interface PetNameError {
    /** `{가족}에 이미 {이름}가 있어요`. [nameWithParticle]은 이름에 `이`/`가`를 붙인 것이다 */
    data class Duplicate(
        val familyName: String,
        val nameWithParticle: String,
    ) : PetNameError {
        override fun toString(): String = "Duplicate(<redacted>)"
    }

    data class Field(
        val error: NicknameError,
    ) : PetNameError
}

/** 반려동물 등록을 연 곳(spec #35 "AI가 정한 것"). */
enum class PetRegisterOrigin {
    /** 가족을 만든 직후(B3). `나중에 할게요`가 있고, 끝나면 오늘 화면이다 */
    SETUP,

    /** 가족 탭의 `+ 등록`. 뒤로 가기가 있고, 끝나면 가족 탭이다(#35 AC-19) */
    FAMILY_TAB,
}

data class PetRegisterUiState(
    val familyName: String,
    /** 가족 탭에서 열면 `나중에 할게요` 대신 뒤로 가기다 */
    val showsBack: Boolean = false,
    /** 첫 종류는 강아지다(spec #18 "AI가 정한 것") */
    val species: PetSpecies = PetSpecies.DOG,
    /** 처음에는 고르지 않는다 */
    val selectedIcon: String? = null,
    val name: NameFieldState = NameFieldState(),
    /** 서버가 같은 이름이라고 거절한 이름(409). 칸의 이름이 이것과 다르면 오류가 사라진다 */
    val rejectedName: String? = null,
    val isSubmitting: Boolean = false,
    val showsSaveFailure: Boolean = false,
) {
    val icons: List<String> get() = PetIcons.icons(species)

    /** 지금 칸의 이름이 거절된 이름이다 */
    val isDuplicate: Boolean get() = rejectedName != null && rejectedName == name.normalized

    /** 종류, 아이콘, 규칙에 맞는 이름이 모두 있어야 켠다(PET-4) */
    val canSubmit: Boolean get() = selectedIcon != null && name.isValid && !isDuplicate && !isSubmitting

    val error: PetNameError?
        get() =
            if (isDuplicate && rejectedName != null) {
                PetNameError.Duplicate(familyName, Josa.attach(rejectedName, Josa.Particle.I_GA))
            } else {
                name.visibleError?.let(PetNameError::Field)
            }

    /** 이름을 로그에 남기지 않는다. */
    override fun toString(): String = "PetRegisterUiState(species=$species, icon=$selectedIcon, submitting=$isSubmitting)"
}

sealed interface PetRegisterAction {
    data class SelectSpecies(
        val species: PetSpecies,
    ) : PetRegisterAction

    data class SelectIcon(
        val code: String,
    ) : PetRegisterAction

    data class ChangeName(
        val text: String,
    ) : PetRegisterAction {
        override fun toString(): String = "ChangeName(<redacted>)"
    }

    data object Submit : PetRegisterAction

    /** 나중에 할게요(PET-11) */
    data object Skip : PetRegisterAction

    data object DismissSaveFailure : PetRegisterAction

    data object Retry : PetRegisterAction
}

/**
 * B3-PetRegister. 종류, 아이콘, 이름을 정해 지금 가족에 반려동물을 등록한다(PET-3, PET-4, PET-8, PET-11).
 * 등록 요청은 화면을 떠나도 끝까지 둔다. 서버에 생긴 반려동물을 앱이 놓치지 않게 한다.
 */
@HiltViewModel(assistedFactory = PetRegisterViewModel.Factory::class)
class PetRegisterViewModel
    @AssistedInject
    constructor(
        @Assisted private val family: Family,
        @Assisted private val origin: PetRegisterOrigin,
        private val pets: PetRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
        launch: LaunchOptionsStore,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                family: Family,
                origin: PetRegisterOrigin,
            ): PetRegisterViewModel
        }

        private val _state =
            MutableStateFlow(
                PetRegisterUiState(
                    familyName = family.name,
                    showsBack =
                        origin == PetRegisterOrigin.FAMILY_TAB,
                ),
            )
        val state: StateFlow<PetRegisterUiState> = _state.asStateFlow()
        private val name = NameFieldEditor(viewModelScope) { change -> _state.update { it.copy(name = change(it.name)) } }

        init {
            if (launch.options.fillsDesignSample) {
                _state.update { it.copy(selectedIcon = PetIcons.icons(PetSpecies.DOG).first()) }
                name.change("콩이")
            }
        }

        fun onAction(action: PetRegisterAction) {
            when (action) {
                // 종류를 바꾸면 고른 아이콘이 풀린다(AC-12)
                is PetRegisterAction.SelectSpecies ->
                    _state.update {
                        if (it.species == action.species) it else it.copy(species = action.species, selectedIcon = null)
                    }
                is PetRegisterAction.SelectIcon -> _state.update { it.copy(selectedIcon = action.code) }
                is PetRegisterAction.ChangeName -> name.change(action.text)
                PetRegisterAction.Submit -> submit()
                // 등록하는 중에는 건너뛰지 않는다. 등록이 끝나면 오늘 화면으로 간다.
                PetRegisterAction.Skip -> if (!_state.value.isSubmitting && origin == PetRegisterOrigin.SETUP) flow.enterFamily(family)
                PetRegisterAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                PetRegisterAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    submit()
                }
            }
        }

        private fun submit() {
            val current = _state.value
            val icon = current.selectedIcon
            if (!current.canSubmit || icon == null) return
            val text = current.name.normalized
            _state.update { it.copy(isSubmitting = true) }
            val session = flow.session
            requests.detach {
                try {
                    when (pets.register(family.id, current.species, text, icon)) {
                        is PetRegisterOutcome.Registered ->
                            if (flow.session == session) {
                                when (origin) {
                                    PetRegisterOrigin.SETUP -> flow.enterFamily(family)
                                    PetRegisterOrigin.FAMILY_TAB -> flow.petRegisteredFromFamilyTab()
                                }
                            }
                        PetRegisterOutcome.DuplicateName -> _state.update { it.copy(rejectedName = text) }
                    }
                } catch (e: AppError) {
                    _state.update { it.copy(showsSaveFailure = true) }
                } finally {
                    _state.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }
