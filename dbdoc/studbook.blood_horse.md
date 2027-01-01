# studbook.blood_horse

## Description

血統馬（軽種馬登録コンテキスト）

## Columns

| Name | Type | Default | Nullable | Children | Parents | Comment |
| ---- | ---- | ------- | -------- | -------- | ------- | ------- |
| id | uuid |  | false | [studbook.breeding_registration](studbook.breeding_registration.md) [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_result](studbook.breeding_result.md) [studbook.horse_ownership](studbook.horse_ownership.md) [studbook.foal_registration_application](studbook.foal_registration_application.md) |  | 識別子（外部採番の UUIDv7） |
| registration_number | varchar(255) |  | false |  |  | 登録番号 |
| sex | varchar(16) |  | false |  |  | 性別（ドメイン enum 名） |
| coat_color | varchar(32) |  | false |  |  | 毛色（ドメイン enum 名） |
| breed_type | varchar(32) |  | false |  |  | 品種区分（ドメイン enum 名） |
| date_of_birth | date |  | false |  |  | 生年月日 |
| breeder | varchar(255) |  | false |  |  | 生産者 |
| inspection_id | uuid |  | false |  | [studbook.horse_inspection](studbook.horse_inspection.md) | 個体識別審査（horse_inspection）の ID |
| name | varchar(255) |  | true |  |  | 馬名（未命名なら NULL） |
| origin_type | varchar(16) |  | false |  |  | 出自の判別子（DOMESTIC/IMPORTED/CARRIED_OVER/BROUGHT_IN） |
| sire_id | uuid |  | true |  | [studbook.blood_horse](studbook.blood_horse.md) | 父馬 ID（内国産のみ） |
| dam_id | uuid |  | true |  | [studbook.blood_horse](studbook.blood_horse.md) | 母馬 ID（内国産・持込馬のみ） |
| origin_country | varchar(255) |  | true |  |  | 原産国（輸入のみ） |
| landing_date | date |  | true |  |  | 輸入上陸日（輸入のみ） |
| version | bigint |  | false |  |  | 楽観ロック用バージョン（新規判定の NULL はエンティティ側のみ。保存済み行は常に非 NULL） |
| world_id | uuid |  | false | [studbook.breeding_registration](studbook.breeding_registration.md) [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_result](studbook.breeding_result.md) [studbook.horse_ownership](studbook.horse_ownership.md) [studbook.foal_registration_application](studbook.foal_registration_application.md) | [iam.world](iam.world.md) [studbook.blood_horse](studbook.blood_horse.md) [studbook.breeding_result](studbook.breeding_result.md) [studbook.horse_inspection](studbook.horse_inspection.md) | この行が属する世界（セーブデータ）のID |
| foreign_sire_name | varchar(255) |  | true |  |  | 父である外国種牡馬の馬名（持込馬のみ） |
| foreign_sire_stud_book_country | varchar(255) |  | true |  |  | 父である外国種牡馬を登録している血統登録機関の国（持込馬のみ） |
| foreign_sire_breed_type | varchar(32) |  | true |  |  | 父である外国種牡馬の品種（持込馬のみ） |
| foreign_sire_coat_color | varchar(32) |  | true |  |  | 父である外国種牡馬の毛色（持込馬のみ） |
| bred_from_breeding_result_id | uuid |  | true |  | [studbook.breeding_result](studbook.breeding_result.md) | 生まれた繁殖成績（内国産・持込馬で繁殖成績から登録したときのみ） |
| bred_from_position | varchar(16) |  | true |  |  | 繁殖成績の中での枠（PRIMARY=様式の表の産駒 / TWIN=双子のもう一頭） |

## Constraints

| Name | Type | Definition |
| ---- | ---- | ---------- |
| chk_blood_horse_bred_from_origin | CHECK | CHECK (((bred_from_breeding_result_id IS NULL) OR ((origin_type)::text = ANY ((ARRAY['DOMESTIC'::character varying, 'BROUGHT_IN'::character varying])::text[])))) |
| chk_blood_horse_bred_from_pair | CHECK | CHECK ((((bred_from_breeding_result_id IS NULL) AND (bred_from_position IS NULL)) OR ((bred_from_breeding_result_id IS NOT NULL) AND (bred_from_position IS NOT NULL)))) |
| chk_blood_horse_bred_from_position | CHECK | CHECK (((bred_from_position IS NULL) OR ((bred_from_position)::text = ANY ((ARRAY['PRIMARY'::character varying, 'TWIN'::character varying])::text[])))) |
| chk_blood_horse_origin | CHECK | CHECK (((((origin_type)::text = 'DOMESTIC'::text) AND (sire_id IS NOT NULL) AND (dam_id IS NOT NULL) AND (origin_country IS NULL) AND (landing_date IS NULL) AND (foreign_sire_name IS NULL) AND (foreign_sire_stud_book_country IS NULL) AND (foreign_sire_breed_type IS NULL) AND (foreign_sire_coat_color IS NULL)) OR (((origin_type)::text = 'IMPORTED'::text) AND (origin_country IS NOT NULL) AND (landing_date IS NOT NULL) AND (sire_id IS NULL) AND (dam_id IS NULL) AND (foreign_sire_name IS NULL) AND (foreign_sire_stud_book_country IS NULL) AND (foreign_sire_breed_type IS NULL) AND (foreign_sire_coat_color IS NULL)) OR (((origin_type)::text = 'CARRIED_OVER'::text) AND (sire_id IS NULL) AND (dam_id IS NULL) AND (origin_country IS NULL) AND (landing_date IS NULL) AND (foreign_sire_name IS NULL) AND (foreign_sire_stud_book_country IS NULL) AND (foreign_sire_breed_type IS NULL) AND (foreign_sire_coat_color IS NULL)) OR (((origin_type)::text = 'BROUGHT_IN'::text) AND (dam_id IS NOT NULL) AND (foreign_sire_name IS NOT NULL) AND (foreign_sire_stud_book_country IS NOT NULL) AND (foreign_sire_breed_type IS NOT NULL) AND (foreign_sire_coat_color IS NOT NULL) AND (sire_id IS NULL) AND (origin_country IS NULL) AND (landing_date IS NULL)))) |
| blood_horse_pkey | PRIMARY KEY | PRIMARY KEY (id) |
| fk_blood_horse_world | FOREIGN KEY | FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE |
| fk_blood_horse_dam | FOREIGN KEY | FOREIGN KEY (world_id, dam_id) REFERENCES studbook.blood_horse(world_id, id) |
| fk_blood_horse_sire | FOREIGN KEY | FOREIGN KEY (world_id, sire_id) REFERENCES studbook.blood_horse(world_id, id) |
| uq_blood_horse_world_id_id | UNIQUE | UNIQUE (world_id, id) |
| fk_blood_horse_bred_from_breeding_result | FOREIGN KEY | FOREIGN KEY (world_id, bred_from_breeding_result_id) REFERENCES studbook.breeding_result(world_id, id) |
| fk_blood_horse_inspection | FOREIGN KEY | FOREIGN KEY (world_id, inspection_id) REFERENCES studbook.horse_inspection(world_id, id) |
| uq_blood_horse_name | UNIQUE | UNIQUE (world_id, name) |
| uq_blood_horse_registration_number | UNIQUE | UNIQUE (world_id, registration_number) |
| uq_blood_horse_bred_from | UNIQUE | UNIQUE (world_id, bred_from_breeding_result_id, bred_from_position) |

## Indexes

| Name | Definition |
| ---- | ---------- |
| blood_horse_pkey | CREATE UNIQUE INDEX blood_horse_pkey ON studbook.blood_horse USING btree (id) |
| uq_blood_horse_world_id_id | CREATE UNIQUE INDEX uq_blood_horse_world_id_id ON studbook.blood_horse USING btree (world_id, id) |
| ix_blood_horse_inspection_id | CREATE INDEX ix_blood_horse_inspection_id ON studbook.blood_horse USING btree (world_id, inspection_id) |
| ix_blood_horse_sire_id | CREATE INDEX ix_blood_horse_sire_id ON studbook.blood_horse USING btree (world_id, sire_id) |
| ix_blood_horse_dam_id | CREATE INDEX ix_blood_horse_dam_id ON studbook.blood_horse USING btree (world_id, dam_id) |
| uq_blood_horse_name | CREATE UNIQUE INDEX uq_blood_horse_name ON studbook.blood_horse USING btree (world_id, name) |
| uq_blood_horse_registration_number | CREATE UNIQUE INDEX uq_blood_horse_registration_number ON studbook.blood_horse USING btree (world_id, registration_number) |
| uq_blood_horse_bred_from | CREATE UNIQUE INDEX uq_blood_horse_bred_from ON studbook.blood_horse USING btree (world_id, bred_from_breeding_result_id, bred_from_position) |

## Triggers

| Name | Definition | Comment |
| ---- | ---------- | ------- |
| trg_blood_horse_world_id_immutable | CREATE TRIGGER trg_blood_horse_world_id_immutable BEFORE UPDATE ON studbook.blood_horse FOR EACH ROW WHEN ((old.world_id IS DISTINCT FROM new.world_id)) EXECUTE FUNCTION iam.reject_world_id_update() | world_id の書き換えを拒否する（行の世界間移動の禁止） |

## Relations

```mermaid
erDiagram

"studbook.breeding_registration" }o--|| "studbook.blood_horse" : "FOREIGN KEY (world_id, registered_horse_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.blood_horse" }o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, dam_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.blood_horse" }o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, sire_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.breeding_result" }o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, covering_stallion_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.horse_ownership" }o--|| "studbook.blood_horse" : "FOREIGN KEY (world_id, blood_horse_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.foal_registration_application" |o--o| "studbook.blood_horse" : "FOREIGN KEY (world_id, blood_horse_id) REFERENCES studbook.blood_horse(world_id, id)"
"studbook.blood_horse" }o--|| "studbook.horse_inspection" : "FOREIGN KEY (world_id, inspection_id) REFERENCES studbook.horse_inspection(world_id, id)"
"studbook.blood_horse" }o--|| "iam.world" : "FOREIGN KEY (world_id) REFERENCES iam.world(id) ON DELETE CASCADE"
"studbook.blood_horse" }o--o| "studbook.breeding_result" : "FOREIGN KEY (world_id, bred_from_breeding_result_id) REFERENCES studbook.breeding_result(world_id, id)"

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
"studbook.horse_ownership" {
  uuid world_id FK
  uuid blood_horse_id FK
  uuid owner_id FK
  date effective_on
  date reported_on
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
"iam.world" {
  uuid id
  uuid account_id FK
  varchar_64_ name
  bigint version
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
