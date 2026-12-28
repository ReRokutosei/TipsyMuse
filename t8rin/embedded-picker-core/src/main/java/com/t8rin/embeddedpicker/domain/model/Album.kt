package com.t8rin.embeddedpicker.domain.model

data class Album(
    val id: Long = 0,
    val label: String,
    val uri: String,
    val timestamp: Long,
    val count: Long = 0,
) {
    companion object {
        const val ALL_ID = -1L
    }
}
