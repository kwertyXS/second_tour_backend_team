package ru.nto.team

import java.time.LocalDateTime

// TODO: implement the exact response DTOs from specification §5.5 (Long IDs, null fields, dates).
data class ProfileDto(
    val name: String,
)
data class RequestListDto (
    val id : Long,
    val fullName: String,
    val validFrom: LocalDateTime,
    val validTo: LocalDateTime,
    val status: RequestStatus,
)
data class RequestDetailsDto(
    val id : Long,
    val fullName: String,
    val phone : String,
    val organization : String? = null,
    val purpose: String,
    val validFrom: LocalDateTime,
    val validTo: LocalDateTime,
    val status: RequestStatus,
    val comment: String? = null,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
)
