package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.Serializable

/** 가족. 가족장은 구성원 중 한 명이다(FAM-8). */
@Serializable
data class Family(
    val id: String,
    val name: String,
    val leaderId: String,
    val members: List<Member>,
)
