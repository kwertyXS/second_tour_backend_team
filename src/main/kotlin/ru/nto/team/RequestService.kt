package ru.nto.team

import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter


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

private fun DecisionBody.status2Enum(exception: RuntimeException = StatusChangeNotAllowed()) : RequestStatus{
    if (this.status.isNullOrBlank()) throw exception
    val status = RequestStatus.entries.firstOrNull { it.name.equals(this.status, true) }
    if (status == null) throw exception
    return status
}


private fun decideCheckStatus(request: RequestStatus, body: RequestStatus, comment: String?) : Boolean =
    (request == RequestStatus.PENDING && body == RequestStatus.APPROVED) || (request == RequestStatus.PENDING && body == RequestStatus.REJECTED && !comment.isNullOrBlank())

@Service
class RequestService (
    private val staffRepository: StaffRepository,
    private val passRequestRepository: PassRequestRepository,
    private val clock: Clock
) {

    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
    fun list(code: String, status: String?): List<RequestListDto> {
        val statusEnum = RequestStatus.entries.firstOrNull { it.name.equals(status, true) }
        val hostId = staffRepository.getByCode(code)?.id ?: throw UserNotAuthorized()
        var requests = passRequestRepository.getAllByHostId(hostId)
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
        return ans
    }

    fun details(code: String, id: Long): RequestDetailsDto {
        val hostId = staffRepository.getByCode(code)?.id ?: throw UserNotAuthorized()
        val request = passRequestRepository.getByHostIdAndId(hostId, id) ?: throw UserNotAuthorized()
        return request.toRequestDetailsDto()
    }
    @Transactional
    fun create(code: String, body: CreateRequestBody): RequestDetailsDto {
        val hostId = staffRepository.getByCode(code) ?: throw UserNotAuthorized()
        val request = PassRequest(
            host = hostId,
            fullName = body.fullName!!,
            phone = body.phone!!,
            organization = body.organization,
            purpose = body.purpose!!,
            validFrom = LocalDateTime.parse(body.validFrom!!, formatter),
            validTo = LocalDateTime.parse(body.validTo!!, formatter),
            createdAt = LocalDateTime.now(clock),
            updatedAt = LocalDateTime.now(clock)
        )
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }




    fun cancel(code: String, id: Long): RequestDetailsDto {
        val hostId = staffRepository.getByCode(code)?.id ?: throw UserNotAuthorized()
        val request = passRequestRepository.getByHostIdAndId(hostId, id) ?: throw UserNotAuthorized()
        if (request.status != RequestStatus.PENDING) throw StatusChangeNotAllowed()
        request.status = RequestStatus.CANCELLED
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }


    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        val request = passRequestRepository.getById(id) ?: throw UserNotAuthorized()
        if (!decideCheckStatus(request.status, body.status2Enum(), body.comment)) throw StatusChangeNotAllowed()
        if (body.status != null) request.status = RequestStatus.valueOf(body.status)
        request.comment = body.comment
        request.updatedAt = LocalDateTime.now(clock)
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }
}
