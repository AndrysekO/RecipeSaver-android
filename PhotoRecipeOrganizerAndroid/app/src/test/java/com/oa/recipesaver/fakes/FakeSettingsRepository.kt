package com.oa.recipesaver.fakes

import com.oa.recipesaver.domain.model.ImageQuality
import com.oa.recipesaver.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory [SettingsRepository] for ViewModel tests. */
class FakeSettingsRepository(
    imageQuality: ImageQuality = ImageQuality.DEFAULT,
) : SettingsRepository {

    private val state = MutableStateFlow(imageQuality)

    override fun observeImageQuality(): Flow<ImageQuality> = state.asStateFlow()

    override suspend fun setImageQuality(quality: ImageQuality) {
        state.value = quality
    }

    override suspend fun getImageQuality(): ImageQuality = state.value
}
