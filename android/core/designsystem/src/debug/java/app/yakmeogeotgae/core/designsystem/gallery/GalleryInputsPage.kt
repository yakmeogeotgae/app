package app.yakmeogeotgae.core.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppCheck
import app.yakmeogeotgae.core.designsystem.component.AppRadio
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ButtonWidth
import app.yakmeogeotgae.core.designsystem.component.CodeInput
import app.yakmeogeotgae.core.designsystem.component.DoseStepper
import app.yakmeogeotgae.core.designsystem.component.SectionTitle
import app.yakmeogeotgae.core.designsystem.component.TimeWheel
import java.time.LocalTime

/** Z5, Z5b의 입력 칸과 수량, 코드, 체크, 시각 고르기 */
@Composable
internal fun GalleryInputsPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    var nickname by remember { mutableStateOf("누나!") }
    var emptyNickname by remember { mutableStateOf("") }
    var longNickname by remember { mutableStateOf("콩이를 세상에서 제일 사랑하는 우리 집 막내 누나 최고") }
    var medicine by remember { mutableStateOf("") }
    var memo by remember { mutableStateOf("가".repeat(201)) }
    var normal by remember { mutableStateOf("심장약") }
    var code by remember { mutableStateOf("KG4A") }
    var codeError by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf("-") }
    var agreed by remember { mutableStateOf(true) }
    var species by remember { mutableIntStateOf(0) }
    var time by remember { mutableStateOf(LocalTime.of(9, 0)) }
    LaunchedEffect(Unit) { if (launch.opensOverlay) codeError = true }

    GalleryScaffold("입력", launch, onBack, background = YakTheme.colors.page) {
        AppTextField(nickname, { nickname = it }, label = "닉네임", error = "한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요", limit = 30)
        AppTextField(emptyNickname, { emptyNickname = it }, label = "닉네임", error = "닉네임을 1자 이상 적어 주세요", limit = 30)
        AppTextField(longNickname, { longNickname = it }, label = "닉네임", error = "30자까지 쓸 수 있어요", limit = 30)
        AppTextField(normal, { normal = it }, label = "약 이름", placeholder = "약 이름", hint = "가족이 함께 쓰는 약 목록에 들어가요", limit = 30)
        AppTextField(medicine, { medicine = it }, label = "약 이름", placeholder = "약 이름", error = "약 이름을 적어 주세요", limit = 30)
        AppTextField(memo, { memo = it }, label = "메모", limit = 200, isMultiline = true)
        AppTextField(
            "",
            {},
            placeholder = "9분 32초 뒤에 다시 입력할 수 있어요",
            error = "코드를 5번 틀려서 10분 동안 입력을 막았어요",
            isLocked = true,
        )

        SectionTitle("처방")
        DoseStepper(
            timeText = "오전 8:00",
            amountText = "1정",
            decrementLabel = "양 줄이기",
            incrementLabel = "양 늘리기",
            removeLabel = "오전 8:00 지우기",
            onDecrement = {},
            onIncrement = {},
            onRemove = {},
        )

        SectionTitle("초대 코드")
        CodeInput("초대 코드", code, { code = it }, codeError, { completed = it }, Modifier.testTag("GalleryCodeInput"))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s8), verticalAlignment = Alignment.CenterVertically) {
            AppButton(
                if (codeError) "오류 풀기" else "오류 보기",
                { codeError = !codeError },
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                width = ButtonWidth.Hug,
            )
            Text(completed, style = AppType.caption, color = YakTheme.colors.hint, modifier = Modifier.testTag("GalleryCodeCompleted"))
        }

        SectionTitle("체크·라디오")
        AppCheck("위 내용을 확인했어요", agreed, { agreed = it })
        AppRadio("강아지", species == 0, { species = 0 })
        AppRadio("고양이", species == 1, { species = 1 })

        SectionTitle("시각 고르기")
        TimeWheel("먹인 시각", time, { time = it })
    }
}

@Preview(name = "화이트")
@Composable
private fun GalleryInputsLightPreview() {
    YakTheme(darkTheme = false) { GalleryInputsPage(GalleryLaunch()) {} }
}

@Preview(name = "다크")
@Composable
private fun GalleryInputsDarkPreview() {
    YakTheme(darkTheme = true) { GalleryInputsPage(GalleryLaunch()) {} }
}
