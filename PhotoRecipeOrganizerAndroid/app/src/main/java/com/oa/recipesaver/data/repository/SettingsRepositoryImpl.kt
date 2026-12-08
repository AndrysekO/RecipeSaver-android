package com.oa.recipesaver.data.repository

import com.oa.recipesaver.data.prefs.AppPreferences
import com.oa.recipesaver.domain.model.ImageQuality
import com.oa.recipesaver.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val preferences: AppPreferences,
) : SettingsRepository {

    override fun observeImageQuality(): Flow<ImageQuality> = preferences.imageQuality

    override suspend fun setImageQuality(quality: ImageQuality) =
        preferences.setImageQuality(quality)

    override suspend fun getImageQuality(): ImageQuality = preferences.imageQuality.first()
}
