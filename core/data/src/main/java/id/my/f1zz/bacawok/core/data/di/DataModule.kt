package id.my.f1zz.bacawok.core.data.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import id.my.f1zz.bacawok.core.common.AppDispatchers
import id.my.f1zz.bacawok.core.common.DefaultAppDispatchers
import id.my.f1zz.bacawok.core.data.repository.LocalLibraryRepository
import id.my.f1zz.bacawok.core.domain.repository.LibraryRepository
import javax.inject.Singleton

/** Bindings for shared infrastructure provided by the data layer. */
@Module
@InstallIn(SingletonComponent::class)
internal object DispatchersModule {

    @Provides
    @Singleton
    fun provideAppDispatchers(): AppDispatchers = DefaultAppDispatchers
}

/** Binds domain-facing repository interfaces to their local implementations. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(impl: LocalLibraryRepository): LibraryRepository
}
