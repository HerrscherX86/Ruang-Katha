package id.my.f1zz.bacawok.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import id.my.f1zz.bacawok.core.epub.DefaultEpubParser
import id.my.f1zz.bacawok.core.epub.EpubParser
import javax.inject.Singleton

/**
 * Provides the in-house parser to the data layer.
 *
 * `:core:epub-parser` stays free of Hilt (and Android) on purpose, so the binding lives here.
 * Phase 2's import use case will depend on [EpubParser] indirectly through a repository.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object EpubParserModule {

    @Provides
    @Singleton
    fun provideEpubParser(): EpubParser = DefaultEpubParser()
}
