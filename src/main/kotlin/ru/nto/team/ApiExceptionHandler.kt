package ru.nto.team

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

// TODO: implement domain errors and validation errors. This only makes unfinished routes usable.
sealed class ApiException(val status: Int, message: String) : RuntimeException(message)
{
    class UserNotAuthorized : ApiException(401, "Unauthorized")
    class UserParserException : ApiException(400, "Invalid code format")
    class InvalidStatusTransition : ApiException(409, "Invalid status transition")
    class InvalidStatus : ApiException(400, "Invalid status")
    class RequestNotFound : ApiException(404, "Request not found")
    class DuplicateRequest : ApiException(409, "Duplicate request")

}

class ValidationException(val errors: Map<String, String>) : RuntimeException()


//data class ValidationResponseItem(
//    v
//)


@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(ApiException::class)
    fun unfinished(error: ApiException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(error.status).body(mapOf("error" to error.message!!))

    @ExceptionHandler(ValidationException::class)
    fun validation(error: ValidationException): ResponseEntity<Map<String, Map<String, String>>> =
        ResponseEntity.status(400).body(mapOf("error" to error.errors))
}
