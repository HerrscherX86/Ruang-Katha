package id.my.f1zz.ruangkatha.core.domain.model

/** Reading progress state of a book in the user's library. */
enum class ReadingStatus {
    UNREAD,
    IN_PROGRESS,
    FINISHED,
}

/**
 * A book in the local library.
 *
 * Deliberately framework-free: no `Uri`, no Room annotations. The data layer maps its own
 * persistence types onto this model.
 */
data class Book(
    val id: String,
    val title: String,
    val author: String?,
    val readingStatus: ReadingStatus = ReadingStatus.UNREAD,
    val description: String? = null,
    val coverPath: String? = null,
    val addedAt: Long = 0,
    val lastReadAt: Long? = null,
)
