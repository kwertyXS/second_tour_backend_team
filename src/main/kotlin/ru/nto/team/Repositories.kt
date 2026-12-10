package ru.nto.team

import org.springframework.data.jpa.repository.JpaRepository


// TODO: extend JpaRepository only after the corresponding JPA model is connected.
// These interfaces are intentionally not active Spring Data repositories yet.
interface StaffRepository : JpaRepository<Staff, Long> {
    fun findByCode(code: String) : Staff?
//    fun findIdByCode(code: String) : Long?
}
interface PassRequestRepository : JpaRepository<PassRequest, Long> {
    fun getAllByHostId(host: Long) : List<PassRequest>
    fun findByHostIdAndId(hostId: Long, id: Long) : PassRequest?
    fun findAllByHostId(id: Long): List<PassRequest>
}