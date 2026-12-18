import os
import SwiftUI
import Testing
import UIKit
import YakCore
@testable import Yakmeogeotgae

/// 약 화면이 0시의 다시 읽기를 켜는 연결(#161).
@MainActor
struct MedicationScreenTests {
    private let sleeps = OSAllocatedUnfairLock(initialState: 0)

    /// 0시를 기다리기 시작하면 세고, 반복을 바로 끝낸다
    private func makeList() -> MedicationListViewModel {
        let clock = FixedClock(MockData.designTime)
        return MedicationListViewModel(
            familyId: MockData.ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: MockApiClient(clock: clock)),
            clock: clock,
            sleep: { [sleeps] _ in
                sleeps.withLock { $0 += 1 }
                throw CancellationError()
            }
        )
    }

    private func waitsForMidnight(_ screen: some View) async throws -> Bool {
        let host = UIHostingController(rootView: screen.environment(\.scenePhase, .active))
        let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 390, height: 844))
        window.rootViewController = host
        window.isHidden = false
        defer { window.isHidden = true }
        host.view.layoutIfNeeded()
        for _ in 0 ..< 200 where sleeps.withLock({ $0 }) == 0 {
            try await Task.sleep(for: .milliseconds(10))
        }
        return sleeps.withLock { $0 } > 0
    }

    @Test("약 목록 화면은 0시의 다시 읽기를 켠다 [#161]")
    func listScreen() async throws {
        let list = makeList()

        #expect(try await waitsForMidnight(MedicationListScreen(viewModel: list, onFamilyTap: {})))
    }

    @Test("약 상세 화면은 0시의 다시 읽기를 켠다 [#161]")
    func detailScreen() async throws {
        let list = makeList()
        let viewModel = MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list)

        #expect(try await waitsForMidnight(
            MedicationDetailScreen(viewModel: viewModel, list: list)
        ))
    }
}
