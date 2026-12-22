package id.my.f1zz.ruangkatha.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import id.my.f1zz.ruangkatha.core.epub.DefaultEpubParser
import id.my.f1zz.ruangkatha.core.epub.EpubParser
import javax.inject.Singleton

/**
 * Provides the in-house parser to the data layer.
 *
 * `:core:epub-parser` stays free of Hilt (and Android) on purpose, so the binding lives here.
 * The import use case accesses [EpubParser] through the local repository.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object EpubParserModule {

    @Provides
    @Singleton
    fun provideEpubParser(): EpubParser = DefaultEpubParser()
}
