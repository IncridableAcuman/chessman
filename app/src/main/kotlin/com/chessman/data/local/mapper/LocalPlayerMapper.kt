package com.chessman.data.local.mapper

import com.chessman.data.local.entity.LocalPlayerEntity
import com.chessman.domain.model.LocalPlayerProfile

object LocalPlayerMapper {

    fun toDomain(entity: LocalPlayerEntity): LocalPlayerProfile = LocalPlayerProfile(
        id = entity.id,
        displayName = entity.displayName,
        avatarId = entity.avatarId,
        createdAtEpochMillis = entity.createdAtEpochMillis,
        updatedAtEpochMillis = entity.updatedAtEpochMillis,
    )

    fun toEntity(domain: LocalPlayerProfile): LocalPlayerEntity = LocalPlayerEntity(
        id = domain.id,
        displayName = domain.displayName,
        avatarId = domain.avatarId,
        createdAtEpochMillis = domain.createdAtEpochMillis,
        updatedAtEpochMillis = domain.updatedAtEpochMillis,
    )
}
