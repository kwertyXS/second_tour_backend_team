package ru.nto.team

import jakarta.transaction.Transactional
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import ru.nto.team.ApiException.DuplicateRequest
import ru.nto.team.ApiException.InvalidStatus
import ru.nto.team.ApiException.RequestNotFound
import ru.nto.team.ApiException.InvalidStatusTransition
import ru.nto.team.ApiException.UserNotAuthorized
import ru.nto.team.ApiException.UserParserException
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")!!

private fun PassRequest.toRequestDetailsDto() =
    RequestDetailsDto(
        id = this.id!!,
        fullName = this.fullName,
        phone = this.phone,
        organization = this.organization,
        purpose = this.purpose,
        validFrom = this.validFrom,
        validTo = this.validTo,
        status = this.status,
        comment = this.comment,
        createdAt = this.createdAt,
        updatedAt = this.updatedAt
    )

private fun DecisionBody.status2Enum(exception: RuntimeException = InvalidStatusTransition()) : RequestStatus{
    if (this.status.isNullOrBlank()) throw exception
    val status = RequestStatus.entries.firstOrNull { it.name == this.status.trim() }
    if (status == null) throw exception
    return status
}

fun StaffRepository.getStuff(code : String): Staff {
    if (code.length != 4) throw UserParserException()
    code.forEach { it ->
        if (!(it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9'))
            throw UserParserException()
    }
    return findByCode(code) ?: throw UserNotAuthorized()
}

private fun validateDecisionBody(body: DecisionBody) {
    if (body.status2Enum(ValidationException(mapOf("status" to "Invalid status"))) == RequestStatus.REJECTED)
        if (body.comment.isNullOrBlank() || body.comment.length !in 1..500)
            throw ValidationException(mapOf("comment" to "Invalid comment"))
}


private fun validTime(date: String) =
    try {
        LocalDateTime.parse(date, formatter)
        true
    } catch (e: DateTimeParseException) {
        false
    }


private fun checkPhone(phone : String) : Boolean {
    if (phone.length != 12) return false
    if (!phone.startsWith("+7")) return false
    phone.forEach {
        if (!(it in '0'..'9' || it == '+')) return false
    }
    return true
}

private fun validateCreateRequestBody(body: CreateRequestBody, clock: Clock) {
    val errors : MutableMap<String, String> = mutableMapOf()
    if ((body.fullName?.length !in 5..150) ?: true)
        errors["fullName"] = "Invalid fullName"
    if ((body.purpose?.length !in 5..200) ?: true)
        errors["purpose"] = "Invalid purpose"

    if ( body.validFrom == null || !validTime(body.validFrom) || LocalDateTime.parse(body.validFrom, formatter) < LocalDateTime.now(clock))
        errors["validFrom"] = "Invalid validFrom"
    else if ( body.validTo == null || !validTime(body.validTo) ||
        LocalDateTime.parse(body.validTo, formatter) <= LocalDateTime.parse(body.validFrom, formatter) ||
        LocalDateTime.parse(body.validFrom, formatter).toLocalDate() != LocalDateTime.parse(body.validTo, formatter).toLocalDate())
        errors["validTo"] = "Invalid validTo"

    if (body.phone == null || !checkPhone(body.phone))
        errors["phone"] = "Invalid phone"

    if (errors.isEmpty()) return
    throw ValidationException(errors)
}

private fun getTime(clock: Clock) = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)
private fun decideCheckStatus(request: RequestStatus, body: RequestStatus, comment: String?) : Boolean =
    (request == RequestStatus.PENDING && body == RequestStatus.APPROVED) || (request == RequestStatus.PENDING && body == RequestStatus.REJECTED && !comment.isNullOrBlank())

@Service
class RequestService (
    private val staffRepository: StaffRepository,
    private val passRequestRepository: PassRequestRepository,
    private val clock: Clock
) {


    fun list(code: String, status: String?): List<RequestListDto> {
        val statusEnum = RequestStatus.entries.firstOrNull { it.name == status }
        val hostId = staffRepository.getStuff(code).id
        var requests = passRequestRepository.getAllByHostId(hostId)
        if (statusEnum == null && status != null) throw InvalidStatus()
        if (statusEnum != null)
            requests = requests.filter { p -> p.status == statusEnum}

        val ans = ArrayList<RequestListDto>()
        requests.forEach { it ->
            ans.add(RequestListDto(
                id = it.id!!,
                fullName = it.fullName,
                validFrom = it.validFrom,
                validTo = it.validTo,
                status = it.status,
            ))
        }
        return ans.sortedWith (compareBy({it.validFrom}, {it.id}))
    }

    fun details(code: String, id: Long): RequestDetailsDto {
        val hostId = staffRepository.getStuff(code).id
        val request = passRequestRepository.findByHostIdAndId(hostId, id) ?: throw RequestNotFound()
        return request.toRequestDetailsDto()
    }
    @Transactional
    fun create(code: String, body: CreateRequestBody): RequestDetailsDto {
        validateCreateRequestBody(body, clock)
        val host = staffRepository.getStuff(code)
        val validFrom = LocalDateTime.parse(body.validFrom!!, formatter).truncatedTo(ChronoUnit.SECONDS)
        val validTo = LocalDateTime.parse(body.validTo!!, formatter).truncatedTo(ChronoUnit.SECONDS)

        val isDublicate = passRequestRepository.findAllByHostId(host.id).find {
            (it.status == RequestStatus.PENDING || it.status == RequestStatus.APPROVED) &&
                    (validFrom < it.validTo && it.validFrom < validTo)
        } != null
        if (isDublicate) throw DuplicateRequest()

        val request = PassRequest(
            host = host,
            fullName = body.fullName!!,
            phone = body.phone!!,
            organization = body.organization,
            purpose = body.purpose!!,
            validFrom = validFrom,
            validTo = validTo,
            createdAt = getTime(clock),
            updatedAt = getTime(clock)
        )
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }



    @Transactional
    fun cancel(code: String, id: Long): RequestDetailsDto {
        val hostId = staffRepository.getStuff(code).id
        val request = passRequestRepository.findByHostIdAndId(hostId, id) ?: throw RequestNotFound()
        if (request.status != RequestStatus.PENDING) throw InvalidStatusTransition()
        request.status = RequestStatus.CANCELLED
        request.updatedAt = getTime(clock)
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }

    @Transactional
    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        validateDecisionBody(body)
        val request = passRequestRepository.findByIdOrNull(id) ?: throw RequestNotFound()
        if (!decideCheckStatus(request.status, body.status2Enum(), body.comment)) throw InvalidStatusTransition()
        request.status = body.status2Enum()
        request.comment = if (body.status2Enum() != RequestStatus.APPROVED ) body.comment?.trim() else null
        request.updatedAt = getTime(clock)
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }

}
