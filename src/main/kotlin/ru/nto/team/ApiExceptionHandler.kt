package ru.nto.team

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

// TODO: implement domain errors and validation errors. This only makes unfinished routes usable.
class ApiException(val status: Int, message: String) : RuntimeException(message)

@ResponseStatus(value = HttpStatus.UNAUTHORIZED)
class UserNotAuthorized : RuntimeException("Данный код не найден")

@ResponseStatus(value = HttpStatus.CONFLICT)
class StatusChangeNotAllowed : RuntimeException("Данный переход статуса не предусмотрен")


@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(ApiException::class)
    fun unfinished(error: ApiException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(error.status).body(mapOf("error" to error.message!!))
}
