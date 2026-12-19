import SwiftUI
import UIKit
import UniformTypeIdentifiers
import YakCore
import YakDesign

/// 가족 탭과 그 위에 쌓는 화면(내보낸 사람, 반려동물 등록, 이름 바꾸기, 설정). 지금 가족이 바뀌면 새로 만든다(#33 AC-24).
struct FamilyTabStack: View {
    @Bindable var flow: AppFlow
    let dependencies: AppDependencies
    let family: Family
    let session: FamilyTabSession
    @Environment(ToastCenter.self) private var toastCenter

    var body: some View {
        NavigationStack(path: $flow.familyTabPath) {
            FamilyScreen(
                viewModel: session.family,
                onFamilyTap: { flow.showsFamilySwitch = true },
                onBlocked: flow.showBlocked,
                onPetRegister: flow.showPetRegister,
                onPet: { flow.showPetProfile($0) },
                onStarPets: flow.showStarPets,
                onRename: flow.showFamilyRename,
                onSettings: flow.openSettings
            )
            .navigationDestination(for: FamilyTabRoute.self) { route in
                switch route {
                case .blocked:
                    if let blocked = session.blocked {
                        BlockedScreen(viewModel: blocked, onBack: flow.popFamilyTab)
                    }
                case .petRegister:
                    // 뷰모델은 처음 한 번만 만든다. 연 때의 값이 남는다
                    OnceView(
                        make: {
                            FamilyTabSession.makePetRegisterViewModel(
                                family: family, dependencies: dependencies, flow: flow
                            )
                        },
                        content: { PetRegisterScreen(viewModel: $0, onBack: flow.popFamilyTab) }
                    )
                case let .petProfile(id, readOnly):
                    OnceView(
                        make: {
                            PetProfileViewModel(
                                family: family,
                                petId: id,
                                readOnly: readOnly,
                                pets: dependencies.pets,
                                clock: dependencies.clock,
                                errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) },
                                onExit: { [flow, toastCenter] message in
                                    flow.popFamilyTab(if: route)
                                    if let message {
                                        toastCenter.show(AppToastItem(icon: .check, message: message))
                                    }
                                }
                            )
                        },
                        content: {
                            PetProfileScreen(
                                viewModel: $0,
                                onBack: flow.popFamilyTab,
                                onMedication: { flow.requestedMedicationId = $0 }
                            )
                        }
                    )
                case .starPets:
                    OnceView(
                        make: { StarPetsViewModel(familyId: family.id, pets: dependencies.pets) },
                        content: {
                            StarPetsScreen(
                                viewModel: $0,
                                onBack: flow.popFamilyTab,
                                onPet: { flow.showPetProfile($0, readOnly: true) }
                            )
                        }
                    )
                case .rename:
                    // 연 때의 방문 번호와 이름이 남는다
                    OnceView(
                        make: {
                            let results = flow.familyRenameResults(family.id)
                            return FamilyRenameViewModel(
                                familyId: family.id,
                                familyName: family.name,
                                family: dependencies.family,
                                errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) },
                                onRenamed: results.renamed,
                                onForbidden: flow.scoped { [weak viewModel = session.family] in
                                    viewModel?.notifyForbidden()
                                    results.close()
                                },
                                onNotFound: flow.scoped { [flow] in flow.leaveFamily(family.id) }
                            )
                        },
                        content: { FamilyRenameScreen(viewModel: $0, onBack: flow.popFamilyTab) }
                    )
                case let .settings(route):
                    SettingsDestination(route: route, flow: flow, dependencies: dependencies)
                }
            }
        }
        .onChange(of: flow.familyTabPath, initial: true) { _, path in
            session.sync(path: path)
        }
    }
}

extension FamilyTabSession {
    /// 지금 가족의 가족 탭 뷰모델들을 만든다. 디버그 시작 화면이면 열 것을 정해 둔다.
    static func make(family: Family, dependencies: AppDependencies, flow: AppFlow) -> FamilyTabSession {
        let familyViewModel = makeFamilyViewModel(family: family, dependencies: dependencies, flow: flow)
        return FamilyTabSession(
            familyId: family.id,
            family: familyViewModel,
            makeBlocked: { [weak familyViewModel, weak flow] in
                makeBlockedViewModel(family: family, dependencies: dependencies) { [weak familyViewModel, weak flow] in
                    // 가족장이 아니게 됐다. 가족 탭으로 돌아가면 다시 불러온다(AC-22).
                    familyViewModel?.notifyForbidden()
                    flow?.closeBlocked(family.id)
                }
            }
        )
    }

    /// 반려동물 등록. 만든 때의 방문 번호로 닫아, 늦게 끝난 등록이 다시 연 화면을 닫지 않는다(#116)
    static func makePetRegisterViewModel(
        family: Family,
        dependencies: AppDependencies,
        flow: AppFlow
    ) -> PetRegisterViewModel {
        let visit = flow.petRegisterVisit
        return PetRegisterViewModel(
            family: family,
            pets: dependencies.pets,
            errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) },
            onFinished: flow.scoped { [flow] in flow.finishPetRegister(family.id, visit: visit) }
        )
    }

    private static func makeFamilyViewModel(
        family: Family,
        dependencies: AppDependencies,
        flow: AppFlow
    ) -> FamilyViewModel {
        let clock = dependencies.clock
        let invite = InviteShare(kakao: dependencies.kakao, systemSheet: Self.share)
        let viewModel = FamilyViewModel(
            familyId: family.id,
            familyName: family.name,
            family: dependencies.family,
            clock: clock,
            waitUntil: { date in
                let seconds = max(date.timeIntervalSince(clock.now), 0)
                try await Task.sleep(for: .seconds(seconds))
            },
            // 초대 코드는 참여 자격이라 코드가 만료되면 클립보드에서도 지워지게 한다
            copy: { code, expiresAt in
                UIPasteboard.general.setItems(
                    [[UTType.utf8PlainText.identifier: code]],
                    options: [.expirationDate: expiresAt]
                )
            },
            share: { text in
                // lint: task-ok 공유 창을 여는 일은 화면이 바뀌어도 끝나야 한다
                Task { await invite.send(text) }
            },
            onDeleted: flow.scoped { [weak flow] in flow?.leaveFamily(family.id) }
        )
        switch (dependencies.launch.screen, dependencies.launch.dialog) {
        case (.memberMenu, _): viewModel.launchAction = .memberMenu
        case (_, .kick): viewModel.launchAction = .kickDialog
        case (_, .newCode): viewModel.launchAction = .newCodeDialog
        case (_, .deleteFamily): viewModel.launchAction = .deleteDialog
        default: break
        }
        return viewModel
    }

    private static func makeBlockedViewModel(
        family: Family,
        dependencies: AppDependencies,
        onForbidden: @escaping @MainActor () -> Void
    ) -> BlockedViewModel {
        let viewModel = BlockedViewModel(familyId: family.id, family: dependencies.family, onForbidden: onForbidden)
        viewModel.opensUnbanOnLoad = dependencies.launch.dialog == .unban
        return viewModel
    }

    /// 시스템 공유 시트를 연다. `카카오톡으로 보내기`가 카카오톡을 쓰지 못할 때다(`InviteShare`).
    private static func share(_ text: String) {
        let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        guard var top = scene?.keyWindow?.rootViewController else { return }
        while let presented = top.presentedViewController {
            top = presented
        }
        let activity = UIActivityViewController(activityItems: [text], applicationActivities: nil)
        activity.popoverPresentationController?.sourceView = top.view
        top.present(activity, animated: true)
    }
}
