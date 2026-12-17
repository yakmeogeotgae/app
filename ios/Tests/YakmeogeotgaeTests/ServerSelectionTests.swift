import Testing
import YakCore
@testable import Yakmeogeotgae

@Suite("실제 서버와 목의 선택 [#44 AC-8]")
struct ServerSelectionTests {
    private let info: [String: Any] = ["YakAPIBaseURL": "https://api.example.com"]

    @Test("서버 주소가 있고 시작 인자가 없으면 실제 서버를 쓴다")
    func server() {
        #expect(AppDependencies.live(arguments: [], infoDictionary: info).api is LiveApiClient)
    }

    @Test("시작 인자를 주었거나 주소가 임시 값이면 목을 쓴다", arguments: [
        (["-YakSession", "none"], "https://api.example.com"),
        ([], "PLACEHOLDER_API_BASE_URL"),
        ([], "http://api.example.com"),
    ])
    func mock(arguments: [String], url: String) {
        let dependencies = AppDependencies.live(arguments: arguments, infoDictionary: ["YakAPIBaseURL": url])
        #expect(dependencies.api is MockApiClient)
    }
}
