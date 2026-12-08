package com.oa.recipesaver.di

import com.oa.recipesaver.data.repository.RecipeRepositoryImpl
import com.oa.recipesaver.data.repository.SettingsRepositoryImpl
import com.oa.recipesaver.data.repository.ShoppingRepositoryImpl
import com.oa.recipesaver.data.photo.PhotoFileStore
import com.oa.recipesaver.domain.photo.PhotoStore
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.SettingsRepository
import com.oa.recipesaver.domain.repository.ShoppingRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindRecipeRepository(impl: RecipeRepositoryImpl): RecipeRepository

    @Binds
    abstract fun bindShoppingRepository(impl: ShoppingRepositoryImpl): ShoppingRepository

    @Binds
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    abstract fun bindPhotoStore(impl: PhotoFileStore): PhotoStore
}
