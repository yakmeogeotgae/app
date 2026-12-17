import Foundation
import YakCore

/// 약 탭의 글자. 문구는 10-exceptions 4절·7절·8절이고 키는 Android `strings.xml`과 같다.
enum MedicationText {
    static func unit(_ unit: DoseUnit) -> String {
        TodayText.unitText(unit)
    }

    static func rule(_ rule: RepeatRule) -> String {
        switch rule {
        case .daily: String(localized: "med_repeat_daily")
        case let .weekdays(days):
            Weekday.allCases.filter(days.contains).map(weekday).joined(separator: "·")
        case .everyNDays(2): String(localized: "med_repeat_two_days")
        case let .everyNDays(days): String(localized: "med_repeat_days \(days)")
        case let .monthlyDay(day): String(localized: "med_repeat_monthly \(day)")
        }
    }

    /// `오늘 (12월 4일)`, `내일 (12월 5일)`, 그 밖은 `12월 9일`
    static func relativeDay(_ day: LocalDate, today: LocalDate) -> String {
        if day == today {
            return String(localized: "rx_today \(monthDay(day))")
        }
        if day == today.adding(days: 1) {
            return String(localized: "rx_tomorrow \(monthDay(day))")
        }
        return monthDay(day)
    }

    static func endTitle(pet: String, medication: String) -> String {
        String(localized: "rx_end_title \(pet) \(Josa.attach(medication, .eulReul))")
    }

    /// RX-17: 진행 중인 같은 처방
    static func alreadyActiveTitle(pet: String, medication: String) -> String {
        String(localized: "rx_already_title \(Josa.attach(pet, .eunNeun)) \(Josa.attach(medication, .eulReul))")
    }

    static func deleteTitle(medication: String) -> String {
        String(localized: "med_delete_confirm_title \(Josa.attach(medication, .eulReul))")
    }

    static func monthDay(_ day: LocalDate) -> String {
        String(localized: "med_month_day \(day.month) \(day.day)")
    }

    /// `콩이 · 매일 오전 8:00, 오후 8:00 · 12월 10일까지`(D1)
    static func summary(pet: String, prescription: Prescription) -> String {
        let times = prescription.times.map { time($0.time, on: prescription.startDate) }.joined(separator: ", ")
        var text = "\(pet) · \(rule(prescription.repeat)) \(times)"
        if let end = prescription.endDate {
            text += " · " + String(localized: "med_until \(monthDay(end))")
        }
        return text
    }

    /// `매일 · 오전 8:00 1정, 오후 8:00 0.5정`(D2)
    static func schedule(_ prescription: Prescription, unit doseUnit: DoseUnit) -> String {
        let times = prescription.times.map {
            "\(time($0.time, on: prescription.startDate)) \(DoseAmount.text($0.amount))\(unit(doseUnit))"
        }
        return "\(rule(prescription.repeat)) · \(times.joined(separator: ", "))"
    }

    /// 먹이는 중이면 `11월 2일부터 · 끝나는 날 없음`, 끝났으면 `10월 1일 ~ 10월 14일`(D2)
    static func period(_ prescription: Prescription, isActive: Bool, today: LocalDate) -> String {
        let start = monthDay(prescription.startDate)
        guard isActive else {
            // 자동 종료의 `endedAt`은 끝나는 날의 다음 날 0시라(RX-13) 더 이른 날짜를 보인다.
            // 서버는 끝낸 시각을 주지 않는다. 그때 앞날의 끝나는 날은 끝난 날이 아니라 보이지 않는다(#44)
            let planned = prescription.endDate.flatMap { prescription.endedAt == nil && $0 >= today ? nil : $0 }
            let end = [prescription.endedAt.map(LocalDate.init), planned].compactMap(\.self).min()
            return end.map { "\(start) ~ \(monthDay($0))" } ?? start
        }
        let end = prescription.endDate.map { String(localized: "med_until \(monthDay($0))") }
            ?? String(localized: "med_no_end")
        return "\(String(localized: "med_from \(start)")) · \(end)"
    }

    static func time(_ time: LocalTime, on day: LocalDate) -> String {
        KoreanTime.time(day.at(time))
    }

    static func weekday(_ day: Weekday) -> String {
        switch day {
        case .monday: String(localized: "weekday_mon")
        case .tuesday: String(localized: "weekday_tue")
        case .wednesday: String(localized: "weekday_wed")
        case .thursday: String(localized: "weekday_thu")
        case .friday: String(localized: "weekday_fri")
        case .saturday: String(localized: "weekday_sat")
        case .sunday: String(localized: "weekday_sun")
        }
    }
}
