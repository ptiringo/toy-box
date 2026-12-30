package com.example.api.domain.studbook.model.party

import java.util.UUID
import org.jmolecules.ddd.annotation.ValueObject

/** 届出上の個人・法人。馬の所有者、報告義務者、登録申込者を同じ識別子で照合する。操作アカウントとは別に扱う。 */
@ValueObject @JvmInline value class PartyId(val value: UUID)
