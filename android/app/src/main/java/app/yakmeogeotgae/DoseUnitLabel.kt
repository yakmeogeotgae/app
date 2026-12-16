package app.yakmeogeotgae

import androidx.annotation.StringRes
import app.yakmeogeotgae.core.domain.model.DoseUnit

/** 단위의 문구 키(RX-15). 오늘 화면과 약 화면이 함께 쓴다. */
@get:StringRes
val DoseUnit.label: Int
    get() =
        when (this) {
            DoseUnit.TABLET -> R.string.unit_tablet
            DoseUnit.ML -> R.string.unit_ml
            DoseUnit.MG -> R.string.unit_mg
            DoseUnit.PACKET -> R.string.unit_packet
            DoseUnit.CAPSULE -> R.string.unit_capsule
            DoseUnit.DROP -> R.string.unit_drop
            DoseUnit.PIECE -> R.string.unit_piece
            DoseUnit.SPOON -> R.string.unit_spoon
            DoseUnit.TIMES -> R.string.unit_times
        }
