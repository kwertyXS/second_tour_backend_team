package ru.nto.team

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import java.time.LocalDateTime

// TODO: JPA entity for pass_request, including a staff association and generated Long ID.
// No @Entity yet: the unfinished model must not prevent application startup.
@Entity
class PassRequest(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id")
    var host: Staff,
    @Column(length = 150)
    var fullName: String,
    @Column(length = 12)
    var phone: String,
    @Column(length = 150)
    var organization: String?,
    @Column(length = 200)
    var purpose: String,

    @Column
    var validFrom: LocalDateTime,
    @Column
    var validTo: LocalDateTime,

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    var status: RequestStatus = RequestStatus.PENDING,
    @Column(nullable = true, length = 500)
    var comment: String? = null,
    @Column
    var createdAt: LocalDateTime,
    @Column
    var updatedAt: LocalDateTime,
)
