# studbook.foal_registration_application

## Description

産駒の血統登録申込みと第29条第2項の判断

## Columns

| Name | Type | Default | Nullable | Children | Parents | Comment |
| ---- | ---- | ------- | -------- | -------- | ------- | ------- |
| id | uuid |  | false |  |  | 申込ID（再申込みのたびに採番） |
| world_id | uuid |  | false |  | [iam.world](iam.world.md) [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_result](studbook.breeding_result.md) [studbook.party](studbook.party.md) [studbook.breeding_report_violation](studbook.breeding_report_violation.md) | 世界ID |
| breeding_result_id | uuid |  | false |  | [studbook.breeding_result](studbook.breeding_result.md) | 対象産駒の繁殖成績ID |
| owner_id | uuid |  | false |  | [studbook.party](studbook.party.md) [studbook.breeding_report_violation](studbook.breeding_report_violation.md) | 申込者本人（申込時の産駒所有者）ID |
| agent_id | uuid |  | true |  | [studbook.party](studbook.party.md) | 代理人ID |
| dam_owner_at_birth_id | uuid |  | true |  | [studbook.party](studbook.party.md) | 申込時に判明した出生時の母馬所有者ID |
| applied_on | date |  | false |  |  | 申込日 |
| sex | text |  | false |  |  | 性 |
| coat_color | text |  | false |  |  | 毛色 |
| breed_type | text |  | false |  |  | 品種 |
| date_of_birth | date |  | false |  |  | 生年月日 |
| breeder | text |  | false |  |  | 生産者名 |
| review_type | text |  | false |  |  | 未判断・非該当・拒否・不拒否 |
| reviewed_on | date |  | true |  |  | 判断日 |
| violation_result_id | uuid |  | true |  | [studbook.breeding_report_violation](studbook.breeding_report_violation.md) | 判断の根拠となった違反認定の繁殖成績ID |
| decision_reason | text |  | true |  |  | 裁量判断の理由 |
| blood_horse_id | uuid |  | true |  | [studbook.blood_horse](studbook.blood_horse.md) | 通常審査が成立した登録馬ID |

## Constraints

| Name | Type | Definition |
| ---- | ---- | ---------- |
| foal_registration_application_breed_type_check | CHECK | CHECK ((breed_type = ANY (ARRAY['THOROUGHBRED'::text, 'ARAB'::text, 'ANGLO_ARAB'::text, 'THOROUGHBRED_TYPE'::text, 'ARAB_TYPE'::text]))) |
| foal_registration_application_breeder_check | CHECK | CHECK ((breeder ~ '[^[:space:]]'::text)) |
| foal_registration_application_check | CHECK | CHECK (((applied_on >= date_of_birth) AND (reviewed_on >= applied_on))) |
| foal_registration_application_check1 | CHECK | CHECK ((((review_type = 'PENDING'::text) AND (reviewed_on IS NULL)) OR ((review_type = ANY (ARRAY['NOT_APPLICABLE'::text, 'REFUSE'::text, 'DECLINE_TO_REFUSE'::text])) AND (reviewed_on IS NOT NULL)))) |
| foal_registration_application_check2 | CHECK | CHECK ((((review_type = ANY (ARRAY['PENDING'::text, 'NOT_APPLICABLE'::text])) AND (violation_result_id IS NULL) AND (decision_reason IS NULL)) OR ((review_type = ANY (ARRAY['REFUSE'::text, 'DECLINE_TO_REFUSE'::text])) AND (violation_result_id IS NOT NULL) AND (decision_reason IS NOT NULL) AND (decision_reason ~ '[^[:space:]]'::text)))) |
| foal_registration_application_check3 | CHECK | CHECK (((blood_horse_id IS NULL) OR (review_type = ANY (ARRAY['NOT_APPLICABLE'::text, 'DECLINE_TO_REFUSE'::text])))) |
| foal_registration_application_coat_color_check | CHECK | CHECK ((coat_color = ANY (ARRAY['CHESTNUT'::text, 'DARK_CHESTNUT'::text, 'BAY'::text, 'DARK_BAY'::text, 'BROWN'::text, 'BLACK'::text, 'GRAY'::text, 'WHITE'::text]))) |
| foal_registration_application_sex_check | CHECK | CHECK ((sex = ANY (ARRAY['MALE'::text, 'FEMALE'::text]))) |
| fk_foal_registration_application_world_id | FOREIGN KEY | FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE |
| fk_foal_registration_application_blood_horse_id | FOREIGN KEY | FOREIGN KEY (world_id, blood_horse_id) REFERENCES studbook.blood_horse(world_id, id) |
| fk_foal_registration_application_breeding_result_id | FOREIGN KEY | FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id) |
| fk_foal_registration_application_agent_id | FOREIGN KEY | FOREIGN KEY (world_id, agent_id) REFERENCES studbook.party(world_id, id) |
| fk_foal_registration_application_dam_owner_at_birth_id | FOREIGN KEY | FOREIGN KEY (world_id, dam_owner_at_birth_id) REFERENCES studbook.party(world_id, id) |
| fk_foal_registration_application_owner_id | FOREIGN KEY | FOREIGN KEY (world_id, owner_id) REFERENCES studbook.party(world_id, id) |
| fk_app_violation | FOREIGN KEY | FOREIGN KEY (world_id, violation_result_id, owner_id) REFERENCES studbook.breeding_report_violation(world_id, breeding_result_id, liable_party_id) |
| foal_registration_application_pkey | PRIMARY KEY | PRIMARY KEY (id) |
| foal_registration_application_world_id_id_key | UNIQUE | UNIQUE (world_id, id) |
| foal_registration_application_world_id_blood_horse_id_key | UNIQUE | UNIQUE (world_id, blood_horse_id) |

## Indexes

| Name | Definition |
| ---- | ---------- |
| foal_registration_application_pkey | CREATE UNIQUE INDEX foal_registration_application_pkey ON studbook.foal_registration_application USING btree (id) |
| foal_registration_application_world_id_id_key | CREATE UNIQUE INDEX foal_registration_application_world_id_id_key ON studbook.foal_registration_application USING btree (world_id, id) |
| foal_registration_application_world_id_blood_horse_id_key | CREATE UNIQUE INDEX foal_registration_application_world_id_blood_horse_id_key ON studbook.foal_registration_application USING btree (world_id, blood_horse_id) |
| idx_foal_application_result | CREATE INDEX idx_foal_application_result ON studbook.foal_registration_application USING btree (world_id, breeding_result_id) |
| idx_foal_application_owner | CREATE INDEX idx_foal_application_owner ON studbook.foal_registration_application USING btree (world_id, owner_id) |
| idx_foal_application_agent | CREATE INDEX idx_foal_application_agent ON studbook.foal_registration_application USING btree (world_id, agent_id) |
| idx_foal_application_dam_owner | CREATE INDEX idx_foal_application_dam_owner ON studbook.foal_registration_application USING btree (world_id, dam_owner_at_birth_id) |
| idx_foal_application_violation | CREATE INDEX idx_foal_application_violation ON studbook.foal_registration_application USING btree (world_id, violation_result_id, owner_id) |

## Triggers

| Name | Definition | Comment |
| ---- | ---------- | ------- |
| trg_foal_registration_application_world_id_immutable | CREATE TRIGGER trg_foal_registration_application_world_id_immutable BEFORE UPDATE ON studbook.foal_registration_application FOR EACH ROW WHEN ((old.world_id IS DISTINCT FROM new.world_id)) EXECUTE FUNCTION iam.reject_world_id_update() | 世界間の移動を禁止する |

## Relations

```mermaid
erDiagram

"studbook.foal_registration_application" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.foal_registration_application" |o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, blood_horse_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.foal_registration_application" }o--|| "studbook.breeding_result" : "FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.foal_registration_application" }o--o| "studbook.party" : "FOREIGN KEY (world_id, agent_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--o| "studbook.party" : "FOREIGN KEY (world_id, dam_owner_at_birth_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--|| "studbook.party" : "FOREIGN KEY (world_id, owner_id) REFERENCES studbook.party(world_id, id)"
"studbook.foal_registration_application" }o--o| "studbook.breeding_report_violation" : "FOREIGN KEY (world_id, violation_result_id, owner_id) REFERENCES studbook.breeding_report_violation(world_id, breeding_result_id, liable_party_id)"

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
"iam.world" {
  uuid id
  uuid account_id FK
  varchar_64_ name
  bigint version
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
"studbook.party" {
  uuid id
  uuid world_id FK
  text kind
  text name
  bigint version
}
"studbook.breeding_report_violation" {
  uuid world_id FK
  uuid breeding_result_id FK
  uuid liable_party_id FK
  text breach
  date recognized_on
  text recognition_reason
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
