package com.example.api.infrastructure.studbook.registration

import com.example.api.application.studbook.registration.FoalRegistrationApplicationQueries
import com.example.api.application.studbook.registration.FoalRegistrationApplicationView
import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.horse.bloodhorse.BreedType
import com.example.api.domain.studbook.model.horse.bloodhorse.Breeder
import com.example.api.domain.studbook.model.horse.bloodhorse.CoatColor
import com.example.api.domain.studbook.model.horse.bloodhorse.DateOfBirth
import com.example.api.domain.studbook.model.horse.bloodhorse.Sex
import com.example.api.domain.studbook.model.horse.bloodhorse.StudBookEntry
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.registration.BreedingReportBreach
import com.example.api.domain.studbook.model.registration.BreedingReportViolation
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplication
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplicationRepository
import com.example.api.domain.studbook.model.registration.FoalRegistrationForm
import com.example.api.domain.studbook.model.registration.RefusalDecision
import com.example.api.domain.studbook.model.registration.RefusalReview
import com.example.api.domain.studbook.model.registration.RegistrationApplicationId
import com.example.api.domain.studbook.model.registration.ReviewReason
import com.example.api.infrastructure.shared.orThrow
import java.sql.ResultSet
import java.time.LocalDate
import java.util.UUID
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
class JdbcFoalRegistrationApplicationRepository(private val jdbc: JdbcClient) :
    FoalRegistrationApplicationRepository, FoalRegistrationApplicationQueries {
    override fun insert(worldId: WorldId, application: FoalRegistrationApplication) {
        val form = application.form
        val foal = form.foal
        jdbc
            .sql(
                """
                INSERT INTO studbook.foal_registration_application
                    (world_id, id, breeding_result_id, owner_id, agent_id, dam_owner_at_birth_id,
                    applied_on, sex, coat_color, breed_type, date_of_birth, breeder, review_type)
                VALUES (:world, :id, :result, :owner, :agent, :damOwner,
                        :applied, :sex, :coat, :breed, :birth, :breeder, 'PENDING')
                """
                    .trimIndent(),
            )
            .param("world", worldId.value)
            .param("id", application.id.value)
            .param("result", application.breedingResultId.value)
            .param("owner", form.ownerId.value)
            .param("agent", form.agentId?.value)
            .param("damOwner", application.damOwnerAtBirthId?.value)
            .param("applied", form.appliedOn)
            .param("sex", foal.sex.name)
            .param("coat", foal.coatColor.name)
            .param("breed", foal.breedType.name)
            .param("birth", foal.dateOfBirth.value)
            .param("breeder", foal.breeder.name)
            .update()
    }

    override fun findById(worldId: WorldId, id: RegistrationApplicationId) =
        load(worldId, id, false)?.toDomain()

    override fun findForUpdate(worldId: WorldId, id: RegistrationApplicationId) =
        load(worldId, id, true)?.toDomain()

    override fun findApplication(worldId: WorldId, id: RegistrationApplicationId) =
        load(worldId, id, false)

    private fun load(
        worldId: WorldId,
        id: RegistrationApplicationId,
        lock: Boolean,
    ): FoalRegistrationApplicationView? {
        // 同じ繁殖成績に別申込みがあっても、枠を数える前に先行する登録の確定を待つ。
        val locking = if (lock) "FOR UPDATE OF a, b" else ""
        return jdbc
            .sql(
                """
                SELECT a.*, v.liable_party_id, v.breach, v.recognized_on, v.recognition_reason
                FROM studbook.foal_registration_application a
                JOIN studbook.breeding_result b
                    ON b.world_id = a.world_id AND b.id = a.breeding_result_id
                LEFT JOIN studbook.breeding_report_violation v
                    ON v.world_id = a.world_id AND v.breeding_result_id = a.violation_result_id
                WHERE a.world_id = :world AND a.id = :id
                $locking
                """
                    .trimIndent(),
            )
            .param("world", worldId.value)
            .param("id", id.value)
            .query { rs, _ -> rs.application() }
            .optional()
            .orElse(null)
    }

    override fun saveReview(worldId: WorldId, application: FoalRegistrationApplication) {
        val review = application.review
        val decided = review as? RefusalReview.Decided
        val date =
            when (review) {
                RefusalReview.Pending -> error("未判断のまま判断を確定できない")
                is RefusalReview.NotApplicable -> review.reviewedOn
                is RefusalReview.Decided -> review.reviewedOn
            }
        val type =
            when (decided?.decision) {
                null -> "NOT_APPLICABLE"
                is RefusalDecision.Refuse -> "REFUSE"
                is RefusalDecision.DeclineToRefuse -> "DECLINE_TO_REFUSE"
            }
        val count =
            jdbc
                .sql(
                    """
                    UPDATE studbook.foal_registration_application
                    SET review_type = :type, reviewed_on = :date,
                        violation_result_id = :violation, decision_reason = :reason
                    WHERE world_id = :world AND id = :id AND review_type = 'PENDING'
                    """
                        .trimIndent(),
                )
                .param("world", worldId.value)
                .param("id", application.id.value)
                .param("type", type)
                .param("date", date)
                .param("violation", decided?.violation?.breedingResultId?.value)
                .param("reason", decided?.decision?.reason?.value)
                .update()
        check(count == 1) { "判断確定前に申込みが変更された" }
    }

    override fun complete(worldId: WorldId, id: RegistrationApplicationId, horseId: BloodHorseId) {
        val count =
            jdbc
                .sql(
                    """
                    UPDATE studbook.foal_registration_application SET blood_horse_id = :horse
                    WHERE world_id = :world AND id = :id AND blood_horse_id IS NULL
                        AND review_type IN ('NOT_APPLICABLE', 'DECLINE_TO_REFUSE')
                    """
                        .trimIndent(),
                )
                .param("world", worldId.value)
                .param("id", id.value)
                .param("horse", horseId.value)
                .update()
        check(count == 1) { "登録完了前に申込みが変更された" }
    }

    override fun recordViolation(
        worldId: WorldId,
        violation: BreedingReportViolation,
    ): BreedingReportViolation {
        val inserted =
            jdbc
                .sql(
                    """
                    INSERT INTO studbook.breeding_report_violation
                        (world_id, breeding_result_id, liable_party_id, breach,
                        recognized_on, recognition_reason)
                    VALUES (:world, :result, :party, :breach, :date, :reason)
                    ON CONFLICT (world_id, breeding_result_id) DO NOTHING
                    """
                        .trimIndent(),
                )
                .param("world", worldId.value)
                .param("result", violation.breedingResultId.value)
                .param("party", violation.liablePartyId.value)
                .param("breach", violation.breach.name)
                .param("date", violation.recognizedOn)
                .param("reason", violation.reason.value)
                .update()
        if (inserted == 1) return violation
        return jdbc
            .sql(
                """
                SELECT * FROM studbook.breeding_report_violation
                WHERE world_id = :world AND breeding_result_id = :result
                """
                    .trimIndent(),
            )
            .param("world", worldId.value)
            .param("result", violation.breedingResultId.value)
            .query { rs, _ -> rs.violation("breeding_result_id") }
            .single()
    }

    override fun latestViolation(
        worldId: WorldId,
        applicantId: PartyId,
        reviewedOn: LocalDate,
    ): BreedingReportViolation? =
        jdbc
            .sql(
                """
                SELECT * FROM studbook.breeding_report_violation
                WHERE world_id = :world AND liable_party_id = :party AND recognized_on <= :date
                ORDER BY recognized_on DESC, breeding_result_id DESC
                LIMIT 1
                """
                    .trimIndent(),
            )
            .param("world", worldId.value)
            .param("party", applicantId.value)
            .param("date", reviewedOn)
            .query { rs, _ -> rs.violation("breeding_result_id") }
            .optional()
            .orElse(null)
}

private fun ResultSet.violation(column: String) =
    BreedingReportViolation.reconstitute(
        BreedingResultId(getObject(column, UUID::class.java)),
        PartyId(getObject("liable_party_id", UUID::class.java)),
        BreedingReportBreach.valueOf(getString("breach")),
        getObject("recognized_on", LocalDate::class.java),
        ReviewReason.create(getString("recognition_reason")).orThrow(),
    )

private fun ResultSet.review(): RefusalReview {
    val date = getObject("reviewed_on", LocalDate::class.java) ?: return RefusalReview.Pending
    val type = getString("review_type")
    return if (type == "NOT_APPLICABLE") RefusalReview.NotApplicable(date)
    else decidedReview(date, type)
}

private fun ResultSet.decidedReview(date: LocalDate, type: String): RefusalReview.Decided {
    val reason = ReviewReason.create(getString("decision_reason")).orThrow()
    val decision =
        when (type) {
            "REFUSE" -> RefusalDecision.Refuse(reason)
            "DECLINE_TO_REFUSE" -> RefusalDecision.DeclineToRefuse(reason)
            else -> error("未知の判断区分 $type")
        }
    return RefusalReview.Decided(date, violation("violation_result_id"), decision)
}

private fun ResultSet.application() =
    FoalRegistrationApplicationView(
        RegistrationApplicationId(getObject("id", UUID::class.java)),
        FoalRegistrationForm(
            PartyId(getObject("owner_id", UUID::class.java)),
            getObject("applied_on", LocalDate::class.java),
            StudBookEntry(
                Sex.valueOf(getString("sex")),
                CoatColor.valueOf(getString("coat_color")),
                BreedType.valueOf(getString("breed_type")),
                DateOfBirth(getObject("date_of_birth", LocalDate::class.java)),
                Breeder.create(getString("breeder")).orThrow(),
            ),
            getObject("agent_id", UUID::class.java)?.let(::PartyId),
        ),
        BreedingResultId(getObject("breeding_result_id", UUID::class.java)),
        getObject("dam_owner_at_birth_id", UUID::class.java)?.let(::PartyId),
        review(),
        getObject("blood_horse_id", UUID::class.java)?.let(::BloodHorseId),
    )

private fun FoalRegistrationApplicationView.toDomain() =
    FoalRegistrationApplication.reconstitute(
        id,
        form,
        breedingResultId,
        damOwnerAtBirthId,
        review,
        bloodHorseId,
    )
