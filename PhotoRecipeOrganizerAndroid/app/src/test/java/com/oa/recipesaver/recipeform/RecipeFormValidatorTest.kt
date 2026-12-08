package com.oa.recipesaver.recipeform

import android.net.Uri
import com.oa.recipesaver.domain.model.PhotoSlot
import com.oa.recipesaver.feature.recipeform.RecipeFormValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** `09-behavior-contracts.md` §B1. */
class RecipeFormValidatorTest {

    private val validator = RecipeFormValidator()
    private val photo = PhotoSlot.Existing(File("photos/a.jpg"))

    @Test
    fun `title and at least one photo is valid`() {
        val result = validator.validate("Carbonara", listOf(photo))
        assertTrue(result.isValid)
        assertFalse(result.titleError)
        assertFalse(result.photosError)
    }

    @Test
    fun `empty title is invalid`() {
        val result = validator.validate("", listOf(photo))
        assertTrue(result.titleError)
        assertFalse(result.photosError)
    }

    @Test
    fun `whitespace-only title is invalid`() {
        val result = validator.validate("   ", listOf(photo))
        assertTrue(result.titleError)
        assertFalse(result.photosError)
    }

    @Test
    fun `no recipe photos is invalid`() {
        val result = validator.validate("Carbonara", emptyList())
        assertFalse(result.titleError)
        assertTrue(result.photosError)
    }

    @Test
    fun `both flags can be set at once`() {
        val result = validator.validate("", emptyList())
        assertTrue(result.titleError)
        assertTrue(result.photosError)
        assertFalse(result.isValid)
    }

    @Test
    fun `a cover photo is never required and never validated`() {
        // Only the recipe-photo list matters; the cover isn't even an input here.
        assertTrue(validator.validate("Carbonara", listOf(photo)).isValid)
    }
}
