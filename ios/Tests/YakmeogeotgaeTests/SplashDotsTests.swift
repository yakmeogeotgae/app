import SwiftUI
import Testing
@testable import Yakmeogeotgae

/// 부품을 그려 첫 장면의 점 세 개 짙기를 본다
@MainActor
struct SplashDotsTests {
    private func dotAlphas(reduceMotion: Bool) throws -> [UInt8] {
        let renderer = ImageRenderer(
            content: SplashDots().environment(\._accessibilityReduceMotion, reduceMotion)
        )
        renderer.scale = 1
        let image = try #require(renderer.cgImage)
        var pixels = [UInt8](repeating: 0, count: image.width * image.height * 4)
        let context = try #require(CGContext(
            data: &pixels, width: image.width, height: image.height, bitsPerComponent: 8,
            bytesPerRow: image.width * 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        context.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        // 점 셋이 같은 간격이라 너비를 셋으로 나눈 자리의 가운데를 읽는다
        let dot = image.height
        let step = (image.width - dot) / 2
        return (0 ..< 3).map { pixels[(image.height / 2 * image.width + dot / 2 + step * $0) * 4 + 3] }
    }

    @Test("동작 줄이기면 점 세 개가 같은 짙기로 멈춰 있다 [#38 AC-10]")
    func stillWhenReduced() throws {
        let alphas = try dotAlphas(reduceMotion: true)

        #expect(Set(alphas).count == 1)
        #expect(alphas.first == 255)
    }

    @Test("동작 줄이기가 꺼져 있으면 점 하나만 짙다 [#38 AC-9]")
    func oneDotLit() throws {
        let alphas = try dotAlphas(reduceMotion: false)

        // 어느 점이 첫 장면인지는 SwiftUI가 정하므로 수만 본다
        #expect(alphas.filter { $0 == 255 }.count == 1)
    }
}
