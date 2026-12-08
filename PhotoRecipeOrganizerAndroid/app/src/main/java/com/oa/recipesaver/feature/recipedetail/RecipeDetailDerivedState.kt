package com.oa.recipesaver.feature.recipedetail

import com.oa.recipesaver.domain.model.Recipe

/**
 * Whether the notes action button is shown (`09-behavior-contracts.md` §B8).
 *
 * The name in the iOS source is `hasNotes`, which is misleading: the button also appears for a
 * recipe that has **ingredients but no notes**, because the sheet it opens shows both.
 *
 * Blank-but-non-empty notes count as no notes. The spec writes the rule as `notes.isNotEmpty()`,
 * but blank input is already persisted as null (§B9), so treating `"   "` as empty is the same
 * rule stated more defensively — it avoids opening a sheet onto whitespace.
 */
internal val Recipe.showsNotesButton: Boolean
    get() = !notes.isNullOrBlank() || ingredients.isNotEmpty()
