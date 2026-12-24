package com.xp.drink_anytime.di

import android.content.Context
import androidx.room.Room
import com.xp.drink_anytime.data.local.AppDatabase
import com.xp.drink_anytime.data.local.HydrationDao
import com.xp.drink_anytime.data.repository.HydrationRepositoryImpl
import com.xp.drink_anytime.data.repository.SettingsRepositoryImpl
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DB_NAME)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()

    @Provides
    fun provideHydrationDao(database: AppDatabase): HydrationDao = database.hydrationDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindHydrationRepository(impl: HydrationRepositoryImpl): HydrationRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
