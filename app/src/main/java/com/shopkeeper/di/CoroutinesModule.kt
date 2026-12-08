package com.shopkeeper.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** The dispatchers code may use, injected so tests can run the same code on a test dispatcher. */
enum class ShopDispatchers { Default, IO }

/** Selects one of [ShopDispatchers]: `@Dispatcher(ShopDispatchers.Default) dispatcher: CoroutineDispatcher`. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class Dispatcher(val dispatcher: ShopDispatchers)

/**
 * Provides the dispatchers. P3-02 adds the application scope and the clock here, and moves the
 * remaining `Dispatchers.*` references in data and ViewModel code onto these.
 */
@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {

    @Provides
    @Dispatcher(ShopDispatchers.Default)
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Dispatcher(ShopDispatchers.IO)
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}
