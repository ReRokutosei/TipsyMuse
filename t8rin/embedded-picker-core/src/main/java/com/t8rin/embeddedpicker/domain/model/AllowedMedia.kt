package com.t8rin.embeddedpicker.domain.model

sealed class AllowedMedia {
    data class Photos(
        val mimeTypes: Set<String> = emptySet(),
    ) : AllowedMedia()
}
