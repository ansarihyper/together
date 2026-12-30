package com.mzs.app.domain.model

data class Room(
    val id: String,
    val code: String,
    val ownerId: String,
    val partnerId: String? = null,
    val createdAt: String = "",
) {
    val isPaired: Boolean
        get() = !partnerId.isNullOrBlank()
}
