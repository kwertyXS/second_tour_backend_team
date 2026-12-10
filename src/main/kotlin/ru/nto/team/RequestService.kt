package ru.nto.team

import jakarta.transaction.Transactional
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import ru.nto.team.ApiException.RequestNotFound
import ru.nto.team.ApiException.StatusNotAllowed
import ru.nto.team.ApiException.UserNotAuthorized
import ru.nto.team.ApiException.UserParserError
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit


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
    val status = RequestStatus.entries.firstOrNull { it.name.equals(this.status, true) }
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

//fun StaffRepository.getStuffId(code : String): Long {
//    if (code.length != 4) throw UserParserError()
//    code.forEach { it ->
//        if (!(it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9'))
//            throw UserParserError()
//    }
//    return findIdByCode(code) ?: throw UserNotAuthorized()
//}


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
        val request = PassRequest(
            host = host,
            fullName = body.fullName!!,
            phone = body.phone!!,
            organization = body.organization,
            purpose = body.purpose!!,
            validFrom = LocalDateTime.parse(body.validFrom!!, formatter).truncatedTo(ChronoUnit.SECONDS),
            validTo = LocalDateTime.parse(body.validTo!!, formatter).truncatedTo(ChronoUnit.SECONDS),
            createdAt = LocalDateTime.now(clock),
            updatedAt = LocalDateTime.now(clock)
        )
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }




    fun cancel(code: String, id: Long): RequestDetailsDto {
        val hostId = staffRepository.getStuff(code).id
        val request = passRequestRepository.findByHostIdAndId(hostId, id) ?: throw RequestNotFound()
        if (request.status != RequestStatus.PENDING) throw StatusNotAllowed()
        request.status = RequestStatus.CANCELLED
        request.updatedAt = LocalDateTime.now(clock)
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }


    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        val request = passRequestRepository.findByIdOrNull(id) ?: throw RequestNotFound()
        if (!decideCheckStatus(request.status, body.status2Enum(), body.comment)) throw StatusNotAllowed()
        if (body.status != null) request.status = RequestStatus.valueOf(body.status)
        request.comment = body.comment
        request.updatedAt = LocalDateTime.now(clock)
        val savedPass = passRequestRepository.save(request)
        return savedPass.toRequestDetailsDto()
    }
}
