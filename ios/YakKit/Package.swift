// swift-tools-version: 6.2
import PackageDescription

let strict: [SwiftSetting] = [
    .treatAllWarnings(as: .error),
]

let package = Package(
    name: "YakKit",
    defaultLocalization: "ko",
    platforms: [.iOS(.v17)],
    products: [
        .library(name: "YakDesign", targets: ["YakDesign"]),
        .library(name: "YakCore", targets: ["YakCore"]),
    ],
    targets: [
        // 토큰, 부품, 갤러리. 모델과 API를 가져오지 않는다.
        .target(name: "YakDesign", resources: [.process("Resources")], swiftSettings: strict),
        // 모델, ApiClient, TimeRules, Josa. Foundation만 쓴다. 위젯과 워치가 그대로 쓴다.
        .target(name: "YakCore", swiftSettings: strict),
        .testTarget(name: "YakDesignTests", dependencies: ["YakDesign"], swiftSettings: strict),
        .testTarget(name: "YakCoreTests", dependencies: ["YakCore"], swiftSettings: strict),
    ]
)
