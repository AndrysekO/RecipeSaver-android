package com.oa.recipesaver.domain.model

data class Ingredient(
    val id: Long,
    val text: String,
    val appearsInShoppingList: Boolean,
    val position: Int,
)
