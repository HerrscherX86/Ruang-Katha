package id.my.f1zz.ruangkatha.core.domain.reader

import javax.inject.Inject

interface ReaderRepository {
    suspend fun open(id: String): OpenReaderBook?
    suspend fun readImages(id: String, paths: Set<String>): Map<String, ByteArray>
    suspend fun saveLocation(id: String, location: ReadingLocation, finished: Boolean)
    suspend fun resetPreferences(id: String): ReadingPreferences
    suspend fun savePreferences(id: String, preferences: ReadingPreferences)
}

class OpenBookUseCase @Inject constructor(private val repository: ReaderRepository) {
    suspend operator fun invoke(id: String) = repository.open(id)
}

class ReadBookImagesUseCase @Inject constructor(private val repository: ReaderRepository) {
    suspend operator fun invoke(id: String, paths: Set<String>) = repository.readImages(id, paths)
}

fun interface BookImageGallery {
    suspend fun save(bytes: ByteArray)
}

class SaveBookImageUseCase @Inject constructor(
    private val reader: ReaderRepository,
    private val gallery: BookImageGallery,
) {
    suspend operator fun invoke(id: String, path: String) {
        val original = reader.readImages(id, setOf(path)).getValue(path)
        gallery.save(original)
    }
}

class SaveReadingLocationUseCase @Inject constructor(private val repository: ReaderRepository) {
    suspend operator fun invoke(id: String, location: ReadingLocation, finished: Boolean) =
        repository.saveLocation(id, location, finished)
}

class SaveReadingPreferencesUseCase @Inject constructor(private val repository: ReaderRepository) {
    suspend operator fun invoke(id: String, preferences: ReadingPreferences) =
        repository.savePreferences(id, preferences)
}

class ResetReadingPreferencesUseCase @Inject constructor(private val repository: ReaderRepository) {
    suspend operator fun invoke(id: String) = repository.resetPreferences(id)
}
