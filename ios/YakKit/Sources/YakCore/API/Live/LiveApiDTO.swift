import Foundation

/// `shared/openapi.yaml`의 모양. 서버의 id는 숫자고 앱의 id는 문자열이다.
enum Wire {
    struct Envelope<T: Decodable>: Decodable {
        let data: T?
    }

    struct ErrorEnvelope: Decodable {
        struct Body: Decodable {
            struct Extra: Decodable {
                let blockedUntil: Date?
            }

            let code: String
            let data: Extra?

            private enum CodingKeys: String, CodingKey {
                case code, data
            }

            init(from decoder: Decoder) throws {
                let container = try decoder.container(keyedBy: CodingKeys.self)
                code = try container.decode(String.self, forKey: .code)
                // 검증 실패의 `data`는 목록이라 읽지 않는다
                data = try? container.decode(Extra.self, forKey: .data)
            }
        }

        let error: Body
    }

    struct Tokens: Decodable {
        let accessToken: String
        let refreshToken: String

        var model: AuthTokens {
            AuthTokens(accessToken: accessToken, refreshToken: refreshToken)
        }
    }

    struct SignUp: Decodable {
        let accessToken: String
        let refreshToken: String
        let member: MemberDTO
    }

    struct MemberDTO: Decodable {
        let id: Int
        let nickname: String?
        let profileIcon: String?
        let leader: Bool?

        var model: Member {
            Member(id: String(id), nickname: nickname, icon: WireIcon.profile(profileIcon))
        }
    }

    struct FamilyDTO: Decodable {
        let id: Int
        let name: String
    }

    struct Invited: Decodable {
        let id: Int
        let name: String
        let joined: Bool
    }

    struct Removal: Decodable {
        let familyId: Int
        let familyName: String
    }

    struct InviteDTO: Decodable {
        let code: String
        let expiresAt: Date

        var model: Invite {
            Invite(code: code, expiresAt: expiresAt)
        }
    }

    struct PetDTO: Decodable {
        let id: Int
        let type: PetSpecies
        let name: String
        let icon: String

        func model(familyId: String, starred: Bool) -> Pet {
            Pet(
                id: String(id),
                familyId: familyId,
                species: type,
                name: name,
                icon: WireIcon.pet(icon, species: type),
                starredAt: nil,
                isStarred: starred
            )
        }
    }

    struct Medicine: Decodable {
        let id: Int
        let name: String
        let unit: DoseUnit
        let memo: String?

        func model(familyId: String) -> Medication {
            Medication(id: String(id), familyId: familyId, name: name, unit: unit, memo: memo)
        }
    }

    struct DoseTimeDTO: Codable {
        let time: LocalTime
        let amount: Double
    }

    struct PrescriptionDTO: Decodable {
        let id: Int
        let petId: Int
        let medicineId: Int
        let progressStatus: String
        let repeatType: String
        let weekdays: [String]?
        let intervalDays: Int?
        let intervalStartDate: LocalDate?
        let dayOfMonth: Int?
        let doseTimes: [DoseTimeDTO]
        let startDate: LocalDate
        let endDate: LocalDate?

        func model(today: LocalDate) throws -> Prescription {
            let rule: RepeatRule
            switch repeatType {
            case "DAILY": rule = .daily
            case "WEEKDAYS": rule = .weekdays((weekdays ?? []).compactMap(WireDay.weekday))
            case "EVERY_N_DAYS": rule = .everyNDays(intervalDays ?? 1)
            case "MONTHLY": rule = .monthlyDay(dayOfMonth ?? 1)
            default: throw ApiError.server
            }
            let ended = progressStatus == "ENDED"
            return Prescription(
                id: String(id),
                petId: String(petId),
                medicationId: String(medicineId),
                repeat: rule,
                times: doseTimes.map { DoseTime(time: $0.time, amount: $0.amount) },
                startDate: startDate,
                // 일찍 끝낸 처방의 앞날인 끝나는 날은 기간에 보이지 않는다
                endDate: ended && endDate.map { $0 >= today } == true ? nil : endDate,
                endedAt: nil,
                intervalStartDate: intervalStartDate,
                isEnded: ended
            )
        }
    }

    struct RecordDTO: Decodable {
        struct Recorder: Decodable {
            let memberId: Int?
        }

        let type: DoseRecordKind
        let recorder: Recorder
        let recordedAt: Date
        let reason: String?

        /// 탈퇴한 회원은 id가 없다
        var memberId: String {
            recorder.memberId.map(String.init) ?? ""
        }

        var model: DoseRecord {
            DoseRecord(
                kind: type,
                memberId: memberId,
                recordedAt: recordedAt,
                givenAt: nil,
                skipReason: reason,
                canceledAt: nil
            )
        }
    }

    struct DoseDTO: Decodable {
        let id: Int
        let petId: Int
        let medicineId: Int
        let amount: Double
        let scheduledAt: Date
        let progressStatus: DoseStatus
        let record: RecordDTO?

        var model: Dose {
            Dose(
                id: String(id),
                prescriptionId: "",
                petId: String(petId),
                medicationId: String(medicineId),
                scheduledAt: scheduledAt,
                amount: amount,
                status: progressStatus,
                recordedBy: record?.memberId,
                recordedAt: record?.recordedAt,
                givenAt: nil,
                skipReason: record?.reason,
                history: record.map { [$0.model] } ?? []
            )
        }
    }

    struct Receiver: Decodable {
        let memberId: Int
        let availableAt: Date?
    }
}

/// 서버의 아이콘은 순번(`ICON_n`)이다. 회원은 `ProfileIcons`의, 반려동물은 종류 안의 순번이다.
enum WireIcon {
    static func profile(_ value: String?) -> String? {
        value.map { name($0, in: ProfileIcons.all) }
    }

    static func pet(_ value: String, species: PetSpecies) -> String {
        name(value, in: PetIcons.icons(for: species))
    }

    static func value(of icon: String, in icons: [String]) -> String {
        "ICON_\((icons.firstIndex(of: icon) ?? 0) + 1)"
    }

    private static func name(_ value: String, in icons: [String]) -> String {
        let index = (Int(value.dropFirst("ICON_".count)) ?? 1) - 1
        return icons.indices.contains(index) ? icons[index] : icons[0]
    }
}

enum WireDay {
    private static let names: [Weekday: String] = [
        .monday: "MONDAY", .tuesday: "TUESDAY", .wednesday: "WEDNESDAY", .thursday: "THURSDAY",
        .friday: "FRIDAY", .saturday: "SATURDAY", .sunday: "SUNDAY",
    ]

    static func name(_ day: Weekday) -> String {
        names[day] ?? ""
    }

    static func weekday(_ name: String) -> Weekday? {
        names.first { $0.value == name }?.key
    }
}

enum WireBody {
    struct Login: Encodable {
        let provider: SocialProvider
        let providerToken: String
    }

    struct Refresh: Encodable {
        let refreshToken: String
    }

    struct Device: Encodable {
        let refreshToken: String
        let deviceToken: String
    }

    struct SignUp: Encodable {
        let provider: SocialProvider
        let providerToken: String
        let nickname: String
        let profileIcon: String
        let termsAgreed: Bool
        let privacyAgreed: Bool
        let ageConfirmed: Bool
    }

    struct Profile: Encodable {
        let nickname: String
        let profileIcon: String
    }

    struct Withdraw: Encodable {
        struct Leader: Encodable {
            let familyId: Int
            let memberId: Int
        }

        let authorizationCode: String?
        let identityToken: String?
        let nextLeaders: [Leader]
    }

    struct Name: Encodable {
        let name: String
    }

    struct Code: Encodable {
        let code: String
    }

    struct PetForm: Encodable {
        let type: PetSpecies
        let name: String
        let icon: String
    }

    struct PetId: Encodable {
        let petId: Int
    }

    struct Medicine: Encodable {
        let name: String
        let unit: DoseUnit
        let memo: String?
    }

    struct Prescription: Encodable {
        let medicineId: Int?
        let repeatType: String
        let weekdays: [String]?
        let intervalDays: Int?
        let dayOfMonth: Int?
        let nextDoseDate: LocalDate?
        let doseTimes: [Wire.DoseTimeDTO]
        let startDate: LocalDate?
        let endDate: LocalDate?

        init(
            medicineId: Int? = nil,
            rule: RepeatRule,
            times: [DoseTime],
            startDate: LocalDate? = nil,
            endDate: LocalDate?,
            nextDoseDate: LocalDate? = nil
        ) {
            var weekdays: [String]?
            var intervalDays: Int?
            var dayOfMonth: Int?
            switch rule {
            case .daily: repeatType = "DAILY"
            case let .weekdays(days):
                repeatType = "WEEKDAYS"
                weekdays = days.map(WireDay.name)
            case let .everyNDays(days):
                repeatType = "EVERY_N_DAYS"
                intervalDays = days
            case let .monthlyDay(day):
                repeatType = "MONTHLY"
                dayOfMonth = day
            }
            self.medicineId = medicineId
            self.weekdays = weekdays
            self.intervalDays = intervalDays
            self.dayOfMonth = dayOfMonth
            self.nextDoseDate = nextDoseDate
            doseTimes = times.map { Wire.DoseTimeDTO(time: $0.time, amount: $0.amount) }
            self.startDate = startDate
            self.endDate = endDate
        }
    }

    struct PrescriptionId: Encodable {
        let prescriptionId: Int
    }

    struct Give: Encodable {
        let type = "GIVEN"
    }

    struct Skip: Encodable {
        let reason: String?
    }

    struct Nudge: Encodable {
        let receiverIds: [Int]
        let phrase: String
    }
}
