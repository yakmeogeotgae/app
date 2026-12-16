package app.yakmeogeotgae.core.domain.medication

import java.util.Locale

/** 복용 양의 숫자 글자. 단위의 글자는 화면이 문구 키로 붙인다(RX-15). iOS `DoseAmount`와 같다. */
object DoseAmount {
    /** 정수면 소수점 없이(`1`), 아니면 뒤의 0 없이(`0.5`, `0.25`) 적는다. */
    fun text(amount: Double): String =
        if (amount == Math.rint(amount)) {
            amount.toLong().toString()
        } else {
            String.format(Locale.ROOT, "%.2f", amount).trimEnd('0')
        }
}
