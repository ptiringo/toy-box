# iam.world

## Description

プレイヤーごとの世界（セーブデータ）。全ドメインのデータはいずれかの世界に属する

## Columns

| Name | Type | Default | Nullable | Children | Parents | Comment |
| ---- | ---- | ------- | -------- | -------- | ------- | ------- |
| id | uuid |  | false | [racing.jockey](racing.jockey.md) [studbook.breeding_registration](studbook.breeding_registration.md) [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_result](studbook.breeding_result.md) [studbook.horse_inspection](studbook.horse_inspection.md) [studbook.covering_report](studbook.covering_report.md) [shared.idempotency_record](shared.idempotency_record.md) [studbook.party](studbook.party.md) [studbook.horse_ownership](studbook.horse_ownership.md) [studbook.breeding_report_violation](studbook.breeding_report_violation.md) [studbook.foal_registration_application](studbook.foal_registration_application.md) |  | 世界ID（外部採番の UUIDv7） |
| account_id | uuid |  | false |  | [iam.account](iam.account.md) | 世界を所有するアカウントのID（削除時は配下の世界も消える） |
| name | varchar(64) |  | false |  |  | プレイヤーが付けた世界の名前（同一アカウント内で一意） |
| version | bigint |  | false |  |  | 楽観ロック兼 insert 判定用の version |

## Constraints

| Name | Type | Definition |
| ---- | ---- | ---------- |
| fk_world_account | FOREIGN KEY | FOREIGN KEY (account_id) REFERENCES iam.account(id) ON DELETE CASCADE |
| world_pkey | PRIMARY KEY | PRIMARY KEY (id) |
| uq_world_account_id_name | UNIQUE | UNIQUE (account_id, name) |

## Indexes

| Name | Definition |
| ---- | ---------- |
| world_pkey | CREATE UNIQUE INDEX world_pkey ON iam.world USING btree (id) |
| uq_world_account_id_name | CREATE UNIQUE INDEX uq_world_account_id_name ON iam.world USING btree (account_id, name) |

## Relations

```mermaid
erDiagram

"racing.jockey" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_registration" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.blood_horse" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_result" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.horse_inspection" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.covering_report" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"shared.idempotency_record" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.party" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.horse_ownership" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_report_violation" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.foal_registration_application" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"iam.world" }o--|| "iam.account" : "FOREIGN KEY (account_id) REFERENCES iam.account(id) ON DELETE CASCADE"

"iam.world" {
  uuid id
  uuid account_id FK
  varchar_64_ name
  bigint version
}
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
"iam.account" {
  uuid id
  varchar_255_ subject_id
  bigint version
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
