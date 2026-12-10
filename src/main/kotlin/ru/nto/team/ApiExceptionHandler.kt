package ru.nto.team

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

// TODO: implement domain errors and validation errors. This only makes unfinished routes usable.
sealed class ApiException(val status: Int, message: String) : RuntimeException(message)
{
    class UserNotAuthorized : ApiException(401, "Unauthorized")
    class UserParserError : ApiException(400, "Invalid code format")
    class StatusNotAllowed : ApiException(409, "Status not allowed")
    class InvalidStatus : ApiException(400, "Invalid status")
    class RequestNotFound : ApiException(404, "Request not found")
    class DuplicateRequest : ApiException(409, "Duplicate request")
}


@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(ApiException::class)
    fun unfinished(error: ApiException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(error.status).body(mapOf("error" to error.message!!))
}
