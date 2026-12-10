package ru.nto.team

import org.springframework.stereotype.Service

@Service
class StaffService(
    private val repository: StaffRepository
) {
    fun profile(code: String): ProfileDto {
        val profile = repository.getStuff(code)
        return ProfileDto(name = profile.full_name)
    }
}
