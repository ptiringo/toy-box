SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '5min';

CREATE TABLE studbook.breeding_report_violation (
    world_id UUID NOT NULL,
    breeding_result_id UUID NOT NULL,
    liable_party_id UUID NOT NULL,
    breach TEXT NOT NULL,
    recognized_on DATE NOT NULL,
    recognition_reason TEXT NOT NULL,
    CONSTRAINT fk_breeding_report_violation_world_id FOREIGN KEY (world_id)
    REFERENCES iam.world (id) ON DELETE CASCADE,
    CONSTRAINT fk_breeding_report_violation_breeding_result_id FOREIGN KEY (world_id, breeding_result_id)
    REFERENCES studbook.breeding_result (world_id, id),
    CONSTRAINT fk_breeding_report_violation_liable_party_id FOREIGN KEY (world_id, liable_party_id)
    REFERENCES studbook.party (world_id, id),
    PRIMARY KEY (world_id, breeding_result_id),
    UNIQUE (world_id, breeding_result_id, liable_party_id),
    CHECK (breach IN ('MISSED_DEADLINE', 'DELAY_AFTER_CONFIRMATION')),
    CHECK (recognition_reason ~ '[^[:space:]]')
);

-- 同じトランザクションで新設した空の表なので書き込みとの競合はない。
-- squawk-ignore require-concurrent-index-creation
CREATE INDEX idx_violation_applicant ON studbook.breeding_report_violation
(world_id, liable_party_id, recognized_on, breeding_result_id);

COMMENT ON TABLE studbook.breeding_report_violation IS '第25条の繁殖成績報告義務違反の認定';
COMMENT ON COLUMN studbook.breeding_report_violation.world_id IS '世界ID';
COMMENT ON COLUMN studbook.breeding_report_violation.breeding_result_id IS '違反を認定した年次繁殖成績ID';
COMMENT ON COLUMN studbook.breeding_report_violation.liable_party_id IS '当時の報告義務者ID';
COMMENT ON COLUMN studbook.breeding_report_violation.breach IS '期限違反または成績確定後の遅滞';
COMMENT ON COLUMN studbook.breeding_report_violation.recognized_on IS '違反認定日';
COMMENT ON COLUMN studbook.breeding_report_violation.recognition_reason IS '認定理由';

CREATE TRIGGER trg_breeding_report_violation_world_id_immutable
BEFORE UPDATE ON studbook.breeding_report_violation
FOR EACH ROW
WHEN (old.world_id IS DISTINCT FROM new.world_id)
EXECUTE FUNCTION iam.reject_world_id_update();

COMMENT ON TRIGGER trg_breeding_report_violation_world_id_immutable ON studbook.breeding_report_violation IS
'世界間の移動を禁止する';

CREATE TABLE studbook.foal_registration_application (
    id UUID PRIMARY KEY,
    world_id UUID NOT NULL,
    breeding_result_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    agent_id UUID,
    dam_owner_at_birth_id UUID,
    applied_on DATE NOT NULL,
    sex TEXT NOT NULL,
    coat_color TEXT NOT NULL,
    breed_type TEXT NOT NULL,
    date_of_birth DATE NOT NULL,
    breeder TEXT NOT NULL,
    review_type TEXT NOT NULL,
    reviewed_on DATE,
    violation_result_id UUID,
    decision_reason TEXT,
    blood_horse_id UUID,
    CONSTRAINT fk_foal_registration_application_world_id FOREIGN KEY (world_id)
    REFERENCES iam.world (id) ON DELETE CASCADE,
    CONSTRAINT fk_foal_registration_application_breeding_result_id FOREIGN KEY (world_id, breeding_result_id)
    REFERENCES studbook.breeding_result (world_id, id),
    CONSTRAINT fk_foal_registration_application_owner_id FOREIGN KEY (world_id, owner_id)
    REFERENCES studbook.party (world_id, id),
    CONSTRAINT fk_foal_registration_application_agent_id FOREIGN KEY (world_id, agent_id)
    REFERENCES studbook.party (world_id, id),
    CONSTRAINT fk_foal_registration_application_dam_owner_at_birth_id FOREIGN KEY (world_id, dam_owner_at_birth_id)
    REFERENCES studbook.party (world_id, id),
    CONSTRAINT fk_foal_registration_application_blood_horse_id FOREIGN KEY (world_id, blood_horse_id)
    REFERENCES studbook.blood_horse (world_id, id),
    CONSTRAINT fk_app_violation FOREIGN KEY (world_id, violation_result_id, owner_id)
    REFERENCES studbook.breeding_report_violation (world_id, breeding_result_id, liable_party_id),
    UNIQUE (world_id, id),
    UNIQUE (world_id, blood_horse_id),
    CHECK (applied_on >= date_of_birth AND reviewed_on >= applied_on),
    CHECK (breeder ~ '[^[:space:]]'),
    CHECK (sex IN ('MALE', 'FEMALE')),
    CHECK (coat_color IN (
        'CHESTNUT', 'DARK_CHESTNUT', 'BAY', 'DARK_BAY', 'BROWN', 'BLACK', 'GRAY', 'WHITE'
    )),
    CHECK (breed_type IN (
        'THOROUGHBRED', 'ARAB', 'ANGLO_ARAB', 'THOROUGHBRED_TYPE', 'ARAB_TYPE'
    )),
    CHECK (
        (review_type = 'PENDING' AND reviewed_on IS NULL)
        OR (
            review_type IN ('NOT_APPLICABLE', 'REFUSE', 'DECLINE_TO_REFUSE')
            AND reviewed_on IS NOT NULL
        )
    ),
    CHECK (
        (
            review_type IN ('PENDING', 'NOT_APPLICABLE')
            AND violation_result_id IS NULL AND decision_reason IS NULL
        )
        OR (
            review_type IN ('REFUSE', 'DECLINE_TO_REFUSE')
            AND violation_result_id IS NOT NULL AND decision_reason IS NOT NULL
            AND decision_reason ~ '[^[:space:]]'
        )
    ),
    CHECK (blood_horse_id IS NULL OR review_type IN ('NOT_APPLICABLE', 'DECLINE_TO_REFUSE'))
);

-- 同じトランザクションで新設した表に外部キーの参照元を検索する索引を作る。
-- squawk-ignore require-concurrent-index-creation
CREATE INDEX idx_foal_application_result ON studbook.foal_registration_application
(world_id, breeding_result_id);

-- squawk-ignore require-concurrent-index-creation
CREATE INDEX idx_foal_application_owner ON studbook.foal_registration_application
(world_id, owner_id);

-- squawk-ignore require-concurrent-index-creation
CREATE INDEX idx_foal_application_agent ON studbook.foal_registration_application
(world_id, agent_id);

-- squawk-ignore require-concurrent-index-creation
CREATE INDEX idx_foal_application_dam_owner ON studbook.foal_registration_application
(world_id, dam_owner_at_birth_id);

-- squawk-ignore require-concurrent-index-creation
CREATE INDEX idx_foal_application_violation ON studbook.foal_registration_application
(world_id, violation_result_id, owner_id);

COMMENT ON TABLE studbook.foal_registration_application IS '産駒の血統登録申込みと第29条第2項の判断';
COMMENT ON COLUMN studbook.foal_registration_application.id IS '申込ID（再申込みのたびに採番）';
COMMENT ON COLUMN studbook.foal_registration_application.world_id IS '世界ID';
COMMENT ON COLUMN studbook.foal_registration_application.breeding_result_id IS '対象産駒の繁殖成績ID';
COMMENT ON COLUMN studbook.foal_registration_application.owner_id IS '申込者本人（申込時の産駒所有者）ID';
COMMENT ON COLUMN studbook.foal_registration_application.agent_id IS '代理人ID';
COMMENT ON COLUMN studbook.foal_registration_application.dam_owner_at_birth_id IS '申込時に判明した出生時の母馬所有者ID';
COMMENT ON COLUMN studbook.foal_registration_application.applied_on IS '申込日';
COMMENT ON COLUMN studbook.foal_registration_application.sex IS '性';
COMMENT ON COLUMN studbook.foal_registration_application.coat_color IS '毛色';
COMMENT ON COLUMN studbook.foal_registration_application.breed_type IS '品種';
COMMENT ON COLUMN studbook.foal_registration_application.date_of_birth IS '生年月日';
COMMENT ON COLUMN studbook.foal_registration_application.breeder IS '生産者名';
COMMENT ON COLUMN studbook.foal_registration_application.review_type IS '未判断・非該当・拒否・不拒否';
COMMENT ON COLUMN studbook.foal_registration_application.reviewed_on IS '判断日';
COMMENT ON COLUMN studbook.foal_registration_application.violation_result_id IS '判断の根拠となった違反認定の繁殖成績ID';
COMMENT ON COLUMN studbook.foal_registration_application.decision_reason IS '裁量判断の理由';
COMMENT ON COLUMN studbook.foal_registration_application.blood_horse_id IS '通常審査が成立した登録馬ID';

CREATE TRIGGER trg_foal_registration_application_world_id_immutable
BEFORE UPDATE ON studbook.foal_registration_application
FOR EACH ROW
WHEN (old.world_id IS DISTINCT FROM new.world_id)
EXECUTE FUNCTION iam.reject_world_id_update();

COMMENT ON TRIGGER trg_foal_registration_application_world_id_immutable ON studbook.foal_registration_application IS
'世界間の移動を禁止する';
