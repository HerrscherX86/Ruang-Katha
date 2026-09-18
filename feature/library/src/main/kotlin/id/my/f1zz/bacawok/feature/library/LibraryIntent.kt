package id.my.f1zz.bacawok.feature.library

/** User/UI actions handled by `LibraryViewModel` (one-way data flow). */
sealed interface LibraryIntent {

    /** (Re)collect the library, e.g. after an import finished. */
    data object Reload : LibraryIntent
}
