-- 届出上の当事者と、照合を終えた所有記録だけを保存する。
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '5min';

CREATE TABLE studbook.party (
    id UUID PRIMARY KEY,
    world_id UUID NOT NULL,
    kind TEXT NOT NULL,
    name TEXT NOT NULL, -- noqa: RF04
    version BIGINT NOT NULL, -- noqa: RF04
    CONSTRAINT fk_party_world FOREIGN KEY (world_id)
    REFERENCES iam.world (id) ON DELETE CASCADE,
    CONSTRAINT uq_party_world_id UNIQUE (world_id, id),
    CONSTRAINT chk_party_kind CHECK (kind IN ('INDIVIDUAL', 'ORGANIZATION')),
    CONSTRAINT chk_party_name CHECK (name ~ '[^[:space:]]')
);

COMMENT ON TABLE studbook.party IS '軽種馬登録の届出上の当事者（個人・法人）';
COMMENT ON COLUMN studbook.party.id IS '当事者ID';
COMMENT ON COLUMN studbook.party.world_id IS '当事者が属する世界のID';
COMMENT ON COLUMN studbook.party.kind IS '当事者の区分（INDIVIDUAL 個人、ORGANIZATION 法人）';
COMMENT ON COLUMN studbook.party.name IS '届出上の氏名または名称（同名を許す）';
COMMENT ON COLUMN studbook.party.version IS '楽観ロックのバージョン';

CREATE TRIGGER trg_party_world_id_immutable
BEFORE UPDATE ON studbook.party
FOR EACH ROW
WHEN (old.world_id IS DISTINCT FROM new.world_id)
EXECUTE FUNCTION iam.reject_world_id_update();

COMMENT ON TRIGGER trg_party_world_id_immutable ON studbook.party IS
'world_id の書き換えを拒否する（行の世界間移動の禁止）';

CREATE TABLE studbook.horse_ownership (
    world_id UUID NOT NULL,
    blood_horse_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    effective_on DATE NOT NULL,
    reported_on DATE NOT NULL,
    CONSTRAINT pk_horse_ownership PRIMARY KEY (world_id, blood_horse_id, effective_on),
    CONSTRAINT fk_horse_ownership_world FOREIGN KEY (world_id)
    REFERENCES iam.world (id) ON DELETE CASCADE,
    CONSTRAINT fk_horse_ownership_horse FOREIGN KEY (world_id, blood_horse_id)
    REFERENCES studbook.blood_horse (world_id, id),
    CONSTRAINT fk_horse_ownership_owner FOREIGN KEY (world_id, owner_id)
    REFERENCES studbook.party (world_id, id),
    CONSTRAINT chk_horse_ownership_dates CHECK (reported_on >= effective_on)
);

-- 同一トランザクションで作った空のテーブルで、他のセッションからの書き込みはない。
-- squawk-ignore require-concurrent-index-creation
CREATE INDEX idx_horse_ownership_owner ON studbook.horse_ownership (world_id, owner_id);

COMMENT ON TABLE studbook.horse_ownership IS '登録馬の確認済み所有履歴（所有開始日ごとに追記）';
COMMENT ON COLUMN studbook.horse_ownership.world_id IS '所有履歴が属する世界のID';
COMMENT ON COLUMN studbook.horse_ownership.blood_horse_id IS '所有の対象となる軽種馬のID';
COMMENT ON COLUMN studbook.horse_ownership.owner_id IS '届出上の所有者の当事者ID';
COMMENT ON COLUMN studbook.horse_ownership.effective_on IS '所有開始日（異動当日から新所有者）';
COMMENT ON COLUMN studbook.horse_ownership.reported_on IS '所有関係の届出日';

CREATE TRIGGER trg_horse_ownership_world_id_immutable
BEFORE UPDATE ON studbook.horse_ownership
FOR EACH ROW
WHEN (old.world_id IS DISTINCT FROM new.world_id)
EXECUTE FUNCTION iam.reject_world_id_update();

COMMENT ON TRIGGER trg_horse_ownership_world_id_immutable ON studbook.horse_ownership IS
'world_id の書き換えを拒否する（行の世界間移動の禁止）';
