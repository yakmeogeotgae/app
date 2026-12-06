package app.yakmeogeotgae.flow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 화면보다 오래 사는 가족 요청의 자리(spec #20 "AI가 정한 것"). 범위는 액티비티가 완전히 끝날 때 취소된다(`FlowModule`).
 * 가족 만들기와 참여는 [run]으로 한 번만 보낸다. 요청 중에 화면을 떠났다 돌아와 다시 눌러도 그렇다(AC-9, AC-28).
 * 화면을 떠나도 끝까지 둘 일(반려동물 등록, 가족 고르기)은 [detach]로 돌린다. iOS `FamilyRequestGate`와 같다.
 * 메인 스레드에서만 부른다.
 */
class FamilyRequestGate(
    private val scope: CoroutineScope,
) {
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    /** 요청을 시작한다. 이미 진행 중이면 시작하지 않고 false다. */
    fun run(block: suspend () -> Unit): Boolean {
        if (_isBusy.value) return false
        _isBusy.value = true
        scope.launch {
            try {
                block()
            } finally {
                _isBusy.value = false
            }
        }
        return true
    }

    /** 화면을 떠나도 끝까지 둘 일을 시작한다. 진행 중 표시는 바꾸지 않는다. */
    fun detach(block: suspend () -> Unit) {
        scope.launch { block() }
    }
}
