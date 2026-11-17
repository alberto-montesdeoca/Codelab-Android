package com.example.cookbook.data.repository

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Marks the dispatcher repositories use for work that must stay off the main thread. */
@Qualifier @Retention(AnnotationRetention.BINARY) internal annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
internal object IoDispatcherModule {
  @Provides @IoDispatcher fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}
