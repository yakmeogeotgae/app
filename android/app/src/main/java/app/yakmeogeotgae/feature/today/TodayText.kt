package app.yakmeogeotgae.feature.today

import android.content.Context
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.domain.Josa
import app.yakmeogeotgae.core.domain.medication.DoseAmount
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.label
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** 오늘 화면의 글자. 문구는 10-exceptions 5절·7절·8절이고 키는 iOS `TodayText`와 같다. */
class TodayText
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private fun string(
            id: Int,
            vararg args: Any,
        ): String = context.getString(id, *args)

        fun count(
            done: Int,
            total: Int,
        ): String = string(R.string.today_count, done, total)

        fun status(
            done: Int,
            total: Int,
        ): String =
            when {
                done == total -> string(R.string.today_status_all)
                done == 0 -> string(R.string.today_status_none)
                else -> statusSome
            }

        val statusSome: String get() = string(R.string.today_status_some)

        fun dateWithTime(
            date: String,
            time: String,
        ): String = string(R.string.today_date_with_time, date, time)

        fun timeNow(time: String): String = string(R.string.today_time_now, time)

        val missedNote: String get() = string(R.string.today_missed_note)

        fun missedBanner(
            times: List<String>,
            count: Int,
        ): String = string(R.string.today_missed_banner, times.joinToString(", "), count)

        fun foldTitle(count: Int): String = string(R.string.today_fold_title, count)

        /** 모인 시각이 둘 이하면 ` · `로 잇고, 셋 이상이면 `{첫 시각}부터 {끝 시각}까지`(App-2-Home, H4-AllDone) */
        fun foldDetail(times: List<String>): String =
            if (times.size >= 3) {
                string(R.string.today_fold_range, times.first(), times.last())
            } else {
                times.joinToString(" · ")
            }

        val finishedTitle: String get() = string(R.string.today_finished_title)

        fun finishedNext(time: String): String = string(R.string.today_finished_next, Josa.attach(time, Josa.Particle.IEYO_YEYO))

        fun memberName(
            nickname: String,
            isMe: Boolean,
        ): String = if (isMe) nickname + string(R.string.today_me_suffix) else nickname

        val withdrawnMember: String get() = string(R.string.today_withdrawn_member)

        /** `심장약 0.5정` */
        fun doseTitle(
            medication: String,
            amount: Double,
            unit: DoseUnit,
        ): String = string(R.string.today_dose_title, medication, DoseAmount.text(amount), string(unit.label))

        /** `콩이 심장약을 먹였어요. 가족에게 알렸어요` */
        fun givenToast(
            pet: String,
            medication: String,
        ): String = string(R.string.today_given_toast, pet, Josa.attach(medication, Josa.Particle.EUL_REUL))

        /** `오후 7:00 약을 늦게 기록했어요` */
        fun lateToast(time: String): String = string(R.string.today_late_toast, time)

        fun sheetSubtitle(
            pet: String,
            time: String,
        ): String = string(R.string.dose_sheet_subtitle, pet, time)

        fun sheetMissed(subtitle: String): String = string(R.string.dose_sheet_missed, subtitle)

        fun sheetWait(time: String): String = string(R.string.dose_sheet_wait, time)

        /** `콩이 심장약 0.5정 · 오후 8:00` */
        fun skipSummary(
            name: String,
            time: String,
        ): String = sheetSubtitle(name, time)

        val nudgeMessageTime: String get() = string(R.string.nudge_message_time)

        fun nudgeMessagePet(pet: String): String = string(R.string.nudge_message_pet, pet)

        val nudgeMessageRecord: String get() = string(R.string.nudge_message_record)

        val nudgeBannerAll: String get() = string(R.string.nudge_banner_all)

        fun nudgeBannerWait(
            nickname: String,
            minutes: Int,
        ): String = string(R.string.nudge_banner_wait, Josa.attach(nickname, Josa.Particle.EUN_NEUN), minutes)

        fun nudgedToast(nicknames: List<String>): String = string(R.string.nudge_sent_toast, nicknames.joinToString(", "))

        fun recordOthers(nickname: String): String = string(R.string.record_sheet_others, nickname)

        val cancelTitle: String get() = string(R.string.dose_cancel_title)

        fun cancelMessage(
            name: String,
            time: String,
        ): String = string(R.string.dose_cancel_message, name, time)

        val cancelMissedTitle: String get() = string(R.string.dose_cancel_missed_title)

        val cancelMissedMessage: String get() = string(R.string.dose_cancel_missed_message)

        val cancelConfirm: String get() = string(R.string.dose_cancel_confirm)

        val cancelSkipTitle: String get() = string(R.string.dose_cancel_skip_title)

        /** `콩이 관절 영양제 (오후 1:00)를 …`. 조사는 괄호 앞의 말을 따른다. */
        fun cancelSkipMessage(
            name: String,
            time: String,
        ): String {
            val particle = Josa.attach(name, Josa.Particle.EUL_REUL).removePrefix(name)
            return string(R.string.dose_cancel_skip_message, name, time, particle)
        }

        val cancelSkipConfirm: String get() = string(R.string.dose_cancel_skip_confirm)

        fun alreadyGivenTitle(nickname: String): String =
            string(R.string.dose_conflict_given_title, Josa.attach(nickname, Josa.Particle.I_GA))

        fun alreadyGivenMessage(
            name: String,
            time: String,
        ): String = string(R.string.dose_conflict_given_message, Josa.attach(name, Josa.Particle.EUL_REUL), time)

        fun alreadySkippedTitle(nickname: String): String =
            string(R.string.dose_conflict_skipped_title, Josa.attach(nickname, Josa.Particle.I_GA))

        fun alreadySkippedMessage(nickname: String): String = string(R.string.dose_conflict_skipped_message, nickname)
    }
