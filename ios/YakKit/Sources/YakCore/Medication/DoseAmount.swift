import Foundation

/// 복용 양의 숫자 글자. 단위의 글자는 화면이 문구 키로 붙인다(RX-15).
public enum DoseAmount {
    /// 정수면 소수점 없이(`1`), 아니면 뒤의 0 없이(`0.5`, `0.25`) 적는다.
    public static func text(_ amount: Double) -> String {
        if amount == amount.rounded() {
            return String(Int(amount))
        }
        var text = String(format: "%.2f", amount)
        while text.hasSuffix("0") {
            text.removeLast()
        }
        return text
    }
}
