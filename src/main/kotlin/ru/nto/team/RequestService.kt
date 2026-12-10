package ru.nto.team

import jakarta.transaction.Transactional
import jakarta.validation.constraints.FutureOrPresent
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.data.repository.findByIdOrNull
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.stereotype.Service
import ru.nto.team.ApiException.DuplicateRequest
import ru.nto.team.ApiException.RequestNotFound
import ru.nto.team.ApiException.StatusNotAllowed
import ru.nto.team.ApiException.UserNotAuthorized
import ru.nto.team.ApiException.UserParserError
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit




data class CreateRequest(
    @field:Size(min = 5, max = 150)
    @field:NotBlank
    val fullName: String? = null,

//    @field:Size(max = 150)
    val phone: String? = null,
    val organization: String? = null,
    val purpose: String? = null,

    @field:FutureOrPresent() // Clock передать как-то надо будет
    @field:DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @field:NotBlank
    val validFrom: String? = null,


    val validTo: String? = null,
)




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

private fun DecisionBody.status2Enum(exception: RuntimeException = StatusNotAllowed()) : RequestStatus{
    if (this.status.isNullOrBlank()) throw exception
    val status = RequestStatus.entries.firstOrNull { it.name == this.status.trim() }
    if (status == null) throw exception
    return status
}

fun StaffRepository.getStuff(code : String): Staff {
    if (code.length != 4) throw UserParserError()
    code.forEach { it ->
        if (!(it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9'))
            throw UserParserError()
    }
    return findByCode(code) ?: throw UserNotAuthorized()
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

    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")!!
    fun list(code: String, status: String?): List<RequestListDto> {
        val statusEnum = RequestStatus.entries.firstOrNull { it.name == status }
        val hostId = staffRepository.getStuff(code).id
        var requests = passRequestRepository.getAllByHostId(hostId)
        if (statusEnum == null && status != null) throw UserParserError()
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
        if (request.status != RequestStatus.PENDING) throw StatusNotAllowed()
        request.status = RequestStatus.CANCELLED
        request.updatedAt = getTime(clock)
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }

    @Transactional
    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        val request = passRequestRepository.findByIdOrNull(id) ?: throw RequestNotFound()
        if (!decideCheckStatus(request.status, body.status2Enum(), body.comment)) throw StatusNotAllowed()
        request.status = body.status2Enum()
        request.comment = if (body.status2Enum() != RequestStatus.APPROVED ) body.comment?.trim() else null
        request.updatedAt = getTime(clock)
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }

}
