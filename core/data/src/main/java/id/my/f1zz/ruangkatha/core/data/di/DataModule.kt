package id.my.f1zz.ruangkatha.core.data.di

import id.my.f1zz.ruangkatha.core.domain.reader.NotebookRepository
import id.my.f1zz.ruangkatha.core.data.repository.LocalBookImageGallery
import id.my.f1zz.ruangkatha.core.domain.reader.BookImageGallery
import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.my.f1zz.ruangkatha.core.common.AppDispatchers
import id.my.f1zz.ruangkatha.core.common.DefaultAppDispatchers
import id.my.f1zz.ruangkatha.core.data.local.LibraryDatabase
import id.my.f1zz.ruangkatha.core.data.repository.LocalLibraryBackup
import id.my.f1zz.ruangkatha.core.data.repository.LocalLibraryRepository
import id.my.f1zz.ruangkatha.core.data.repository.LocalReaderAnnotationsRepository
import id.my.f1zz.ruangkatha.core.data.repository.LocalReaderRepository
import id.my.f1zz.ruangkatha.core.data.repository.LocalSettingsRepository
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotationsRepository
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderRepository
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryEdits
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryRepository
import id.my.f1zz.ruangkatha.core.domain.settings.LibraryBackup
import id.my.f1zz.ruangkatha.core.domain.settings.SettingsRepository
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferencesRepository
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
    abstract fun bindGallery(impl: LocalBookImageGallery): BookImageGallery

    @Binds
    abstract fun bindBackup(impl: LocalLibraryBackup): LibraryBackup

    @Binds
    abstract fun bindShelf(impl: LocalSettingsRepository): ShelfPreferencesRepository

    @Binds
    abstract fun bindSettings(impl: LocalSettingsRepository): SettingsRepository

    @Binds
    abstract fun bindLibraryRepository(impl: LocalLibraryRepository): LibraryRepository

    @Binds
    abstract fun bindLibraryEdits(impl: LocalLibraryRepository): LibraryEdits

    @Binds
    abstract fun bindReaderRepository(impl: LocalReaderRepository): ReaderRepository

    @Binds
    abstract fun bindNotebook(impl: LocalReaderAnnotationsRepository): NotebookRepository

    @Binds
    abstract fun bindReaderAnnotations(impl: LocalReaderAnnotationsRepository): ReaderAnnotationsRepository
}

@Module
@InstallIn(SingletonComponent::class)
internal object LibraryDatabaseModule {

    @Provides
    @Singleton
    fun provideLibraryDatabase(@ApplicationContext context: Context): LibraryDatabase =
        Room.databaseBuilder(context, LibraryDatabase::class.java, "library.db").build()
}
