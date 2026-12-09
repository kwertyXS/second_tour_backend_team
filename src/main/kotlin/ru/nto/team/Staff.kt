package ru.nto.team

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

// TODO: connect this class to staff using JPA; id is generated, code is unique.
//class Staff(var id: Long = 0, var code: String = "", var fullName: String = "")
//

@Entity
@Table(name = "staff")
class Staff (
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id : Long = 0,

    @Column(unique = true, length = 4, nullable = false)
    var code: String,

    @Column(nullable = false, )
    var full_name : String,
)
