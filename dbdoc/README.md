# toy-box DB schema

## Tables

| Name | Columns | Comment | Type |
| ---- | ------- | ------- | ---- |
| [racing.jockey](racing.jockey.md) | 5 | 騎手（JRA 競馬コンテキスト） | BASE TABLE |
| [studbook.breeding_registration](studbook.breeding_registration.md) | 8 | 繁殖登録（軽種馬登録コンテキスト） | BASE TABLE |
| [studbook.blood_horse](studbook.blood_horse.md) | 22 | 血統馬（軽種馬登録コンテキスト） | BASE TABLE |
| [studbook.breeding_result](studbook.breeding_result.md) | 20 | 繁殖成績（軽種馬登録コンテキスト） | BASE TABLE |
| [studbook.horse_inspection](studbook.horse_inspection.md) | 9 | 個体識別審査・親子判定（軽種馬登録コンテキスト） | BASE TABLE |
| [studbook.covering_report](studbook.covering_report.md) | 6 | 種付成績報告書（様式第13号）の年次提出記録（種牡馬×種付年） | BASE TABLE |
| [iam.account](iam.account.md) | 3 | この API の利用者アカウント（IdP の subject に世界を結びつける） | BASE TABLE |
| [iam.world](iam.world.md) | 4 | プレイヤーごとの世界（セーブデータ）。全ドメインのデータはいずれかの世界に属する | BASE TABLE |
| [shared.idempotency_record](shared.idempotency_record.md) | 5 | 再送を識別する冪等キーの記録（Idempotency-Key ヘッダ） | BASE TABLE |
| [studbook.party](studbook.party.md) | 5 | 軽種馬登録の届出上の当事者（個人・法人） | BASE TABLE |
| [studbook.horse_ownership](studbook.horse_ownership.md) | 5 | 登録馬の確認済み所有履歴（所有開始日ごとに追記） | BASE TABLE |
| [studbook.breeding_report_violation](studbook.breeding_report_violation.md) | 6 | 第25条の繁殖成績報告義務違反の認定 | BASE TABLE |
| [studbook.foal_registration_application](studbook.foal_registration_application.md) | 17 | 産駒の血統登録申込みと第29条第2項の判断 | BASE TABLE |

## Stored procedures and functions

| Name | ReturnType | Arguments | Type |
| ---- | ------- | ------- | ---- |
| iam.reject_world_id_update | trigger |  | FUNCTION |

## Relations

```mermaid
erDiagram

"racing.jockey" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_registration" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_registration" }o--|| "studbook.blood_horse" : "FOREIGN KEY (world_id, registered_horse_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.blood_horse" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.blood_horse" }o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, dam_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.blood_horse" }o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, sire_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.blood_horse" }o--o| "studbook.breeding_result" : "FOREIGN KEY (world_id, bred_from_breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.blood_horse" }o--|| "studbook.horse_inspection" : "FOREIGN KEY (world_id, inspection_id) REFERENCES studbook.horse_inspection(world_id, id)"
"studbook.breeding_result" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_result" }o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, covering_stallion_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.breeding_result" }o--|| "studbook.breeding_registration" : "FOREIGN KEY (world_id, breeding_registration_id) REFERENCES studbook.breeding_registration(world_id, id)"
"studbook.horse_inspection" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.covering_report" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.covering_report" }o--|| "studbook.breeding_registration" : "FOREIGN KEY (world_id, stallion_breeding_registration_id) REFERENCES studbook.breeding_registration(world_id, id)"
"iam.world" }o--|| "iam.account" : "FOREIGN KEY (account_id) REFERENCES iam.account(id) ON DELETE CASCADE"
"shared.idempotency_record" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.party" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.horse_ownership" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.horse_ownership" }o--|| "studbook.blood_horse" : "FOREIGN KEY (world_id, blood_horse_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.horse_ownership" }o--|| "studbook.party" : "FOREIGN KEY (world_id, owner_id) REFERENCES studbook.party(world_id, id)"
"studbook.breeding_report_violation" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_report_violation" |o--|| "studbook.breeding_result" : "FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.breeding_report_violation" }o--|| "studbook.party" : "FOREIGN KEY (world_id, liable_party_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.foal_registration_application" |o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, blood_horse_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.foal_registration_application" }o--|| "studbook.breeding_result" : "FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.foal_registration_application" }o--o| "studbook.party" : "FOREIGN KEY (world_id, agent_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--o| "studbook.party" : "FOREIGN KEY (world_id, dam_owner_at_birth_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--|| "studbook.party" : "FOREIGN KEY (world_id, owner_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--o| "studbook.breeding_report_violation" : "FOREIGN KEY (world_id, violation_result_id, owner_id) REFERENCES studbook.breeding_report_violation(world_id, breeding_result_id, liable_party_id)"

"racing.jockey" {
  uuid id
  varchar_255_ first_name
  varchar_255_ last_name
  bigint version
  uuid world_id FK
}
"studbook.breeding_registration" {
  uuid id
  varchar_255_ registration_number
  uuid registered_horse_id FK
  varchar_32_ breeding_role
  varchar_32_ retirement_reason
  date retirement_occurred_on
  bigint version
  uuid world_id FK
}
"studbook.blood_horse" {
  uuid id
  varchar_255_ registration_number
  varchar_16_ sex
  varchar_32_ coat_color
  varchar_32_ breed_type
  date date_of_birth
  varchar_255_ breeder
  uuid inspection_id FK
  varchar_255_ name
  varchar_16_ origin_type
  uuid sire_id FK
  uuid dam_id FK
  varchar_255_ origin_country
  date landing_date
  bigint version
  uuid world_id FK
  varchar_255_ foreign_sire_name
  varchar_255_ foreign_sire_stud_book_country
  varchar_32_ foreign_sire_breed_type
  varchar_32_ foreign_sire_coat_color
  uuid bred_from_breeding_result_id FK
  varchar_16_ bred_from_position
}
"studbook.breeding_result" {
  uuid id
  uuid breeding_registration_id FK
  integer breeding_year
  uuid covering_stallion_id FK
  date covering_date
  varchar_255_ covering_place
  varchar_255_ covering_certificate_number
  varchar_32_ outcome_type
  date outcome_foaling_date
  bigint version
  date report_submitted_on
  uuid world_id FK
  varchar_16_ covering_type
  varchar_255_ covering_foreign_sire_name
  varchar_255_ covering_foreign_sire_stud_book_country
  varchar_32_ covering_foreign_sire_breed_type
  varchar_32_ covering_foreign_sire_coat_color
  varchar_255_ covering_country
  varchar_255_ covering_proof_number
  date outcome_twin_foaling_date
}
"studbook.horse_inspection" {
  uuid id
  varchar_64_ microchip_number
  varchar_32_ parentage_type
  varchar_16_ dna_parentage_result
  varchar_255_ feature_hair_whorl
  varchar_255_ feature_white_markings
  varchar_255_ feature_nose_print
  bigint version
  uuid world_id FK
}
"studbook.covering_report" {
  uuid id
  uuid stallion_breeding_registration_id FK
  integer covering_year
  date submitted_on
  bigint version
  uuid world_id FK
}
"iam.account" {
  uuid id
  varchar_255_ subject_id
  bigint version
}
"iam.world" {
  uuid id
  uuid account_id FK
  varchar_64_ name
  bigint version
}
"shared.idempotency_record" {
  uuid world_id FK
  varchar_255_ idempotency_key
  varchar_64_ request_fingerprint
  uuid resource_id
  timestamp_with_time_zone created_at
}
"studbook.party" {
  uuid id
  uuid world_id FK
  text kind
  text name
  bigint version
}
"studbook.horse_ownership" {
  uuid world_id FK
  uuid blood_horse_id FK
  uuid owner_id FK
  date effective_on
  date reported_on
}
"studbook.breeding_report_violation" {
  uuid world_id FK
  uuid breeding_result_id FK
  uuid liable_party_id FK
  text breach
  date recognized_on
  text recognition_reason
}
"studbook.foal_registration_application" {
  uuid id
  uuid world_id FK
  uuid breeding_result_id FK
  uuid owner_id FK
  uuid agent_id FK
  uuid dam_owner_at_birth_id FK
  date applied_on
  text sex
  text coat_color
  text breed_type
  date date_of_birth
  text breeder
  text review_type
  date reviewed_on
  uuid violation_result_id FK
  text decision_reason
  uuid blood_horse_id FK
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
