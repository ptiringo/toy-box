# studbook.breeding_result

## Description

繁殖成績（軽種馬登録コンテキスト）

## Columns

| Name | Type | Default | Nullable | Children | Parents | Comment |
| ---- | ---- | ------- | -------- | -------- | ------- | ------- |
| id | uuid |  | false | [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_report_violation](studbook.breeding_report_violation.md) [studbook.foal_registration_application](studbook.foal_registration_application.md) |  | 識別子（外部採番の UUIDv7） |
| breeding_registration_id | uuid |  | false |  | [studbook.breeding_registration](studbook.breeding_registration.md) | 対象の繁殖登録 ID |
| breeding_year | integer |  | false |  |  | 繁殖年（java.time.Year の int 値） |
| covering_stallion_id | uuid |  | true |  | [studbook.blood_horse](studbook.blood_horse.md) | 種付種牡馬 ID（国内種付のみ。それ以外は NULL） |
| covering_date | date |  | true |  |  | 種付日（種付なしは NULL） |
| covering_place | varchar(255) |  | true |  |  | 種付場所（国内種付のみ・任意） |
| covering_certificate_number | varchar(255) |  | true |  |  | 種付証明書番号（国内種付のみ。それ以外は NULL） |
| outcome_type | varchar(32) |  | true |  |  | 分娩結果の判別子（NOT_COVERED/LIVE_FOAL 等） |
| outcome_foaling_date | date |  | true |  |  | 分娩日（生産 LIVE_FOAL のときのみ） |
| version | bigint |  | false |  |  | 楽観ロック用バージョン（新規判定の NULL はエンティティ側のみ。保存済み行は常に非 NULL） |
| report_submitted_on | date |  | true |  |  | 繁殖成績報告書（様式第14号）の提出日（未提出は NULL） |
| world_id | uuid |  | false | [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_report_violation](studbook.breeding_report_violation.md) [studbook.foal_registration_application](studbook.foal_registration_application.md) | [iam.world](iam.world.md) [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_registration](studbook.breeding_registration.md) | この行が属する世界（セーブデータ）のID |
| covering_type | varchar(16) |  | true |  |  | 種付の判別子（DOMESTIC=国内種付/OVERSEAS=海外種付。種付なしは NULL） |
| covering_foreign_sire_name | varchar(255) |  | true |  |  | 外国種牡馬の馬名（海外種付のみ） |
| covering_foreign_sire_stud_book_country | varchar(255) |  | true |  |  | 外国種牡馬を登録している血統登録機関の国（海外種付のみ） |
| covering_foreign_sire_breed_type | varchar(32) |  | true |  |  | 外国種牡馬の品種（海外種付のみ） |
| covering_foreign_sire_coat_color | varchar(32) |  | true |  |  | 外国種牡馬の毛色（海外種付のみ） |
| covering_country | varchar(255) |  | true |  |  | 種付が行われた国（海外種付のみ） |
| covering_proof_number | varchar(255) |  | true |  |  | 種付国の血統登録機関が発行した種付事実の証明の番号（海外種付のみ） |
| outcome_twin_foaling_date | date |  | true |  |  | 双子のもう一頭の分娩日（生産 LIVE_FOAL で双子のときのみ。様式第14号裏「双子の繁殖成績」） |

## Constraints

| Name | Type | Definition |
| ---- | ---- | ---------- |
| chk_breeding_result_covering | CHECK | CHECK ((((covering_type IS NULL) AND (covering_date IS NULL) AND (covering_stallion_id IS NULL) AND (covering_place IS NULL) AND (covering_certificate_number IS NULL) AND (covering_foreign_sire_name IS NULL) AND (covering_foreign_sire_stud_book_country IS NULL) AND (covering_foreign_sire_breed_type IS NULL) AND (covering_foreign_sire_coat_color IS NULL) AND (covering_country IS NULL) AND (covering_proof_number IS NULL)) OR ((covering_type IS NOT NULL) AND ((covering_type)::text = 'DOMESTIC'::text) AND (covering_date IS NOT NULL) AND (covering_stallion_id IS NOT NULL) AND (covering_certificate_number IS NOT NULL) AND (covering_foreign_sire_name IS NULL) AND (covering_foreign_sire_stud_book_country IS NULL) AND (covering_foreign_sire_breed_type IS NULL) AND (covering_foreign_sire_coat_color IS NULL) AND (covering_country IS NULL) AND (covering_proof_number IS NULL)) OR ((covering_type IS NOT NULL) AND ((covering_type)::text = 'OVERSEAS'::text) AND (covering_date IS NOT NULL) AND (covering_foreign_sire_name IS NOT NULL) AND (covering_foreign_sire_stud_book_country IS NOT NULL) AND (covering_foreign_sire_breed_type IS NOT NULL) AND (covering_foreign_sire_coat_color IS NOT NULL) AND (covering_country IS NOT NULL) AND (covering_proof_number IS NOT NULL) AND (covering_stallion_id IS NULL) AND (covering_place IS NULL) AND (covering_certificate_number IS NULL)))) |
| chk_breeding_result_foaling_date | CHECK | CHECK (((outcome_foaling_date IS NULL) OR ((outcome_type IS NOT NULL) AND ((outcome_type)::text = 'LIVE_FOAL'::text)))) |
| chk_breeding_result_outcome_covering | CHECK | CHECK ((((covering_date IS NULL) AND (outcome_type IS NOT NULL) AND ((outcome_type)::text = 'NOT_COVERED'::text)) OR ((covering_date IS NOT NULL) AND ((outcome_type IS NULL) OR ((outcome_type)::text <> 'NOT_COVERED'::text))))) |
| chk_breeding_result_report_needs_outcome | CHECK | CHECK (((report_submitted_on IS NULL) OR (outcome_type IS NOT NULL))) |
| chk_breeding_result_twin_foaling_date | CHECK | CHECK (((outcome_twin_foaling_date IS NULL) OR ((outcome_type IS NOT NULL) AND ((outcome_type)::text = 'LIVE_FOAL'::text)))) |
| breeding_result_pkey | PRIMARY KEY | PRIMARY KEY (id) |
| uq_breeding_result_registration_year | UNIQUE | UNIQUE (breeding_registration_id, breeding_year) |
| fk_breeding_result_world | FOREIGN KEY | FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE |
| fk_breeding_result_covering_stallion | FOREIGN KEY | FOREIGN KEY (world_id, covering_stallion_id) REFERENCES studbook.blood_horse(world_id, id) |
| fk_breeding_result_breeding_registration | FOREIGN KEY | FOREIGN KEY (world_id, breeding_registration_id) REFERENCES studbook.breeding_registration(world_id, id) |
| uq_breeding_result_world_id_id | UNIQUE | UNIQUE (world_id, id) |

## Indexes

| Name | Definition |
| ---- | ---------- |
| breeding_result_pkey | CREATE UNIQUE INDEX breeding_result_pkey ON studbook.breeding_result USING btree (id) |
| uq_breeding_result_registration_year | CREATE UNIQUE INDEX uq_breeding_result_registration_year ON studbook.breeding_result USING btree (breeding_registration_id, breeding_year) |
| uq_breeding_result_world_id_id | CREATE UNIQUE INDEX uq_breeding_result_world_id_id ON studbook.breeding_result USING btree (world_id, id) |
| ix_breeding_result_registration_year | CREATE INDEX ix_breeding_result_registration_year ON studbook.breeding_result USING btree (world_id, breeding_registration_id, breeding_year) |
| ix_breeding_result_covering_stallion_id | CREATE INDEX ix_breeding_result_covering_stallion_id ON studbook.breeding_result USING btree (world_id, covering_stallion_id) |

## Triggers

| Name | Definition | Comment |
| ---- | ---------- | ------- |
| trg_breeding_result_world_id_immutable | CREATE TRIGGER trg_breeding_result_world_id_immutable BEFORE UPDATE ON studbook.breeding_result FOR EACH ROW WHEN ((old.world_id IS DISTINCT FROM new.world_id)) EXECUTE FUNCTION iam.reject_world_id_update() | world_id の書き換えを拒否する（行の世界間移動の禁止） |

## Relations

```mermaid
erDiagram

"studbook.blood_horse" }o--o| "studbook.breeding_result" : "FOREIGN KEY (world_id, bred_from_breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.breeding_report_violation" |o--|| "studbook.breeding_result" : "FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.foal_registration_application" }o--|| "studbook.breeding_result" : "FOREIGN KEY (world_id, breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"
"studbook.breeding_result" }o--|| "studbook.breeding_registration" : "FOREIGN KEY (world_id, breeding_registration_id) REFERENCES studbook.breeding_registration(world_id, id)"
"studbook.breeding_result" }o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, covering_stallion_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.breeding_result" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"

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
"iam.world" {
  uuid id
  uuid account_id FK
  varchar_64_ name
  bigint version
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
