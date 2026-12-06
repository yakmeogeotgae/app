// 약먹었개 그림 이름 (dev-kit/android/res/drawable 과 같아요)
// 아이콘은 검은 선으로 그려 두었으니 Icon(painterResource(..), tint = ...)로 색을 입혀요.
// 마스코트·아바타·발도장은 Image(painterResource(..))로 원래 색 그대로 써요.
// iOS 쪽 Assets.xcassets 이름과 똑같이 맞췄어요.
// 패키지 이름과 R import는 프로젝트에 맞게 바꿔요.

package app.yakmeogeotgae.core.designsystem

import androidx.annotation.DrawableRes
// import app.yakmeogeotgae.core.designsystem.R

object AppIcons {
    val apple = R.drawable.ic_apple
    val bell = R.drawable.ic_bell
    val cal = R.drawable.ic_cal
    val check = R.drawable.ic_check
    val chevD = R.drawable.ic_chev_d
    val chevL = R.drawable.ic_chev_l
    val chevR = R.drawable.ic_chev_r
    val clock = R.drawable.ic_clock
    val cloudOff = R.drawable.ic_cloud_off
    val copy = R.drawable.ic_copy
    val crown = R.drawable.ic_crown
    val door = R.drawable.ic_door
    val edit = R.drawable.ic_edit
    val eye = R.drawable.ic_eye
    val gear = R.drawable.ic_gear
    val heart = R.drawable.ic_heart
    val hourglass = R.drawable.ic_hourglass
    val info = R.drawable.ic_info
    val kakao = R.drawable.ic_kakao
    val lock = R.drawable.ic_lock
    val logout = R.drawable.ic_logout
    val more = R.drawable.ic_more
    val phone = R.drawable.ic_phone
    val pill = R.drawable.ic_pill
    val plus = R.drawable.ic_plus
    val refresh = R.drawable.ic_refresh
    val search = R.drawable.ic_search
    val send = R.drawable.ic_send
    val skip = R.drawable.ic_skip
    val sparkle = R.drawable.ic_sparkle
    val star = R.drawable.ic_star
    val trash = R.drawable.ic_trash
    val undo = R.drawable.ic_undo
    val users = R.drawable.ic_users
    val warn = R.drawable.ic_warn
    val x = R.drawable.ic_x
}

enum class MascotMood {
    Happy,   // 기본
    Cheer,   // 먹였어요 직후, 마지막 약 완료 효과
    Sleep,   // 다 챙김, 기록 없는 날
    Sad,     // 놓침, 오류, 내보내짐
    Worry;   // 알림 꺼짐

    /** 코랄 면 위에서는 sticker = true (흰 테두리) */
    @DrawableRes
    fun drawable(sticker: Boolean = false): Int = when (this) {
        Happy -> if (sticker) R.drawable.mascot_happy_sticker else R.drawable.mascot_happy
        Cheer -> if (sticker) R.drawable.mascot_cheer_sticker else R.drawable.mascot_cheer
        Sleep -> if (sticker) R.drawable.mascot_sleep_sticker else R.drawable.mascot_sleep
        Sad -> if (sticker) R.drawable.mascot_sad_sticker else R.drawable.mascot_sad
        Worry -> if (sticker) R.drawable.mascot_worry_sticker else R.drawable.mascot_worry
    }
}

enum class PetIcon(@DrawableRes val drawable: Int) {
    Dog1(R.drawable.pet_dog1), Dog2(R.drawable.pet_dog2), Dog3(R.drawable.pet_dog3), Dog4(R.drawable.pet_dog4),
    Cat1(R.drawable.pet_cat1), Cat2(R.drawable.pet_cat2), Cat3(R.drawable.pet_cat3), Cat4(R.drawable.pet_cat4),
}

enum class MemberIcon(@DrawableRes val drawable: Int) {
    Sun(R.drawable.member_sun), Flower(R.drawable.member_flower), Leaf(R.drawable.member_leaf), Cloud(R.drawable.member_cloud),
    Star(R.drawable.member_star), Moon(R.drawable.member_moon), Heart(R.drawable.member_heart), Drop(R.drawable.member_drop),
}

object EffectImages {
    /** 발도장: 먹였어요 완료 효과(M3b)에만 써요 */
    val paw = R.drawable.effect_paw
}
