package com.oa.recipesaver.domain.repository

import com.oa.recipesaver.domain.model.ImageQuality
import kotlinx.coroutines.flow.Flow

/**
 * User settings. Only image quality is stored — rating and in-app purchases are out of scope on
 * Android (`10-out-of-scope.md`).
 */
interface SettingsRepository {
    fun observeImageQuality(): Flow<ImageQuality>

    /** Persists immediately; affects only recipe photos saved from here on (§B13). */
    suspend fun setImageQuality(quality: ImageQuality)

    /** One-shot read for the save path, which must use the value current at save time (§B13). */
    suspend fun getImageQuality(): ImageQuality
}
