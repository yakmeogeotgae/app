#if canImport(UIKit)
    import SwiftUI
    import Testing
    @testable import YakDesign

    /// 마스코트의 바닥 그림자 (#62). 패키지 테스트에는 그림 파일이 없어 그림자만 그려진다.
    @MainActor
    struct MascotShadowTests {
        /// 120 틀로 보아 (26, 105)인 점의 불투명도. 그림이 닿지 않고 그림자 타원 안인 점이다
        private func alpha(_ mascot: Mascot) throws -> UInt8 {
            let renderer = ImageRenderer(content: mascot)
            renderer.scale = 1
            let image = try #require(renderer.cgImage)
            var pixel = [UInt8](repeating: 0, count: 4)
            let context = try #require(CGContext(
                data: &pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4,
                space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            ))
            // CGContext는 아래가 0이라 위에서 y번째 줄은 image.height - y - 1이다
            let x = image.width * 26 / 120
            let y = image.height * 105 / 120
            context.draw(image, in: CGRect(x: -x, y: -(image.height - y - 1), width: image.width, height: image.height))
            return pixel[3]
        }

        @Test("[#62 AC-1] 마스코트는 바닥 그림자를 그린다")
        func drawsShadow() throws {
            #expect(try alpha(Mascot(.happy, size: 120)) > 0)
        }

        @Test("마지막 약 완료 효과의 마스코트는 그림자가 없다 [#161]")
        func donePopHidesShadow() throws {
            #expect(try alpha(DoneMascotPop<Int>.mascot) == 0)
        }

        @Test("[#62 AC-2] shadow를 끄면 그림자가 없다")
        func hidesShadow() throws {
            #expect(try alpha(Mascot(.happy, size: 120, shadow: false)) == 0)
        }
    }
#endif
