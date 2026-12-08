package com.oa.recipesaver.domain.model

import java.io.File

data class RecipePhoto(
    val id: String,
    val file: File,
    val position: Int,
)
