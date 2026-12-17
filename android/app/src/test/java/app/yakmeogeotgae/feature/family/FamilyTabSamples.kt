package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.domain.family.InviteRemaining
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.PetSpecies

/** 화면 테스트의 가족 탭 상태. 시안 App-5-Family의 값이다. */
object FamilyTabSamples {
    val taepung = FamilyMember("member-taepung", "태풍", "cloud", leader = true, joinedAt = null)
    val mom = FamilyMember("member-mom", "엄마", "flower", leader = false, joinedAt = null)
    val dad = FamilyMember("member-dad", "아빠", "leaf", leader = false, joinedAt = null)

    fun leader(): FamilyUiState =
        FamilyUiState(
            familyName = "콩이네",
            loadState = LoadState.LOADED,
            isLeader = true,
            invite = InviteCardState.Code("K7Q2MX", InviteRemaining.HoursAndMinutes(23, 12)),
            members =
                FamilyMemberItems(
                    listOf(
                        FamilyMemberItem(taepung, "태풍", isMe = true, showsMenu = false),
                        FamilyMemberItem(mom, "엄마", isMe = false, showsMenu = true),
                        FamilyMemberItem(dad, "아빠", isMe = false, showsMenu = true),
                    ),
                ),
            pets = FamilyPetItems(listOf(FamilyPetItem("pet-kong", "콩이", "dog1", PetSpecies.DOG, 3))),
            starredCount = 1,
            bannedCount = 1,
        )

    fun member(): FamilyUiState =
        leader().copy(
            isLeader = false,
            invite = InviteCardState.MemberNote("태풍이"),
            members =
                FamilyMemberItems(
                    listOf(
                        FamilyMemberItem(taepung, "태풍", isMe = false, showsMenu = false),
                        FamilyMemberItem(mom, "엄마", isMe = true, showsMenu = false),
                    ),
                ),
        )
}

/** 뿌리 화면 테스트의 가족 탭 칸 */
@Composable
fun FamilyTabForTest(modifier: Modifier) {
    FamilyContent(FamilyTabSamples.leader(), onAction = {}, onFamilyTap = {}, onBlocked = {}, onPetRegister = {}, modifier = modifier)
}
