# studbook.breeding_report_violation

## Description

第25条の繁殖成績報告義務違反の認定

## Columns

| Name | Type | Default | Nullable | Children | Parents | Comment |
| ---- | ---- | ------- | -------- | -------- | ------- | ------- |
| world_id | uuid |  | false | [studbook.foal_registration_application](studbook.foal_registration_application.md) | [iam.world](iam.world.md) [studbook.breeding_result](studbook.breeding_result.md) [studbook.party](studbook.party.md) | 世界ID |
| breeding_result_id | uuid |  | false | [studbook.foal_registration_application](studbook.foal_registration_application.md) | [studbook.breeding_result](studbook.breeding_result.md) | 違反を認定した年次繁殖成績ID |
| liable_party_id | uuid |  | false | [studbook.foal_registration_application](studbook.foal_registration_application.md) | [studbook.party](studbook.party.md) | 当時の報告義務者ID |
| breach | text |  | false |  |  | 期限違反または成績確定後の遅滞 |
| recognized_on | date |  | false |  |  | 違反認定日 |
| recognition_reason | text |  | false |  |  | 認定理由 |

## Constraints

| Name | Type | Definition |
| ---- | ---- | ---------- |
| breeding_report_violation_breach_check | CHECK | CHECK ((breach = ANY (ARRAY['MISSED_DEADLINE'::text, 'DELAY_AFTER_CONFIRMATION'::text]))) |
| breeding_report_violation_recognition_reason_check | CHECK | CHECK ((recognition_reason ~ '[^[:space:]]'::text)) |
| fk_breeding_report_violation_world_id | FOREIGN KEY | FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE |
| fk_breeding_report_violation_breeding_result_id | FOREIGN KEY | FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id) |
| fk_breeding_report_violation_liable_party_id | FOREIGN KEY | FOREIGN KEY (world_id, liable_party_id) REFERENCES studbook.party(world_id, id) |
| breeding_report_violation_pkey | PRIMARY KEY | PRIMARY KEY (world_id, breeding_result_id) |
| breeding_report_violation_world_id_breeding_result_id_liabl_key | UNIQUE | UNIQUE (world_id, breeding_result_id, liable_party_id) |

## Indexes

| Name | Definition |
| ---- | ---------- |
| breeding_report_violation_pkey | CREATE UNIQUE INDEX breeding_report_violation_pkey ON studbook.breeding_report_violation USING btree (world_id, breeding_result_id) |
| breeding_report_violation_world_id_breeding_result_id_liabl_key | CREATE UNIQUE INDEX breeding_report_violation_world_id_breeding_result_id_liabl_key ON studbook.breeding_report_violation USING btree (world_id, breeding_result_id, liable_party_id) |
| idx_violation_applicant | CREATE INDEX idx_violation_applicant ON studbook.breeding_report_violation USING btree (world_id, liable_party_id, recognized_on, breeding_result_id) |

## Triggers

| Name | Definition | Comment |
| ---- | ---------- | ------- |
| trg_breeding_report_violation_world_id_immutable | CREATE TRIGGER trg_breeding_report_violation_world_id_immutable BEFORE UPDATE ON studbook.breeding_report_violation FOR EACH ROW WHEN ((old.world_id IS DISTINCT FROM new.world_id)) EXECUTE FUNCTION iam.reject_world_id_update() | 世界間の移動を禁止する |

## Relations

```mermaid
erDiagram

"studbook.breeding_report_violation" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.breeding_report_violation" |o--|| "studbook.breeding_result" : "FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.breeding_report_violation" }o--|| "studbook.party" : "FOREIGN KEY (world_id, liable_party_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--o| "studbook.breeding_report_violation" : "FOREIGN KEY (world_id, violation_result_id, owner_id) REFERENCES studbook.breeding_report_violation(world_id, breeding_result_id, liable_party_id)"

"studbook.breeding_report_violation" {
  uuid world_id FK
  uuid breeding_result_id FK
  uuid liable_party_id FK
  text breach
  date recognized_on
  text recognition_reason
}
"iam.world" {
  uuid id
  uuid account_id FK
  varchar_64_ name
  bigint version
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
"studbook.party" {
  uuid id
  uuid world_id FK
  text kind
  text name
  bigint version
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
