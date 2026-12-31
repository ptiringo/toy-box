package com.example.api.domain.studbook.model.ownership

import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import org.jmolecules.ddd.annotation.Repository

/** 登録馬に履歴がないときは空の履歴、その世界に馬がいないときは null。 */
@Repository
interface HorseOwnershipHistoryRepository {
    fun findByHorseId(worldId: WorldId, horseId: BloodHorseId): HorseOwnershipHistory?

    /** 初回の記録も含め、同じ馬の追記をトランザクション内で直列化する。 */
    fun findForUpdate(worldId: WorldId, horseId: BloodHorseId): HorseOwnershipHistory?

    /** ロックして読み取った履歴で新たに受理した記録だけを追記する。 */
    fun append(worldId: WorldId, horseId: BloodHorseId, record: OwnershipRecord)
}
