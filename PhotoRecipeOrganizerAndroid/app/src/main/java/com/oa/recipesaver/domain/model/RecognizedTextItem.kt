package com.oa.recipesaver.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class RecognizedTextItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isSelected: Boolean = true,
)
