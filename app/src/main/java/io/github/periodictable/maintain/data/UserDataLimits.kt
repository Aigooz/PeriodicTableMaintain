package io.github.periodictable.maintain.data

internal object UserDataLimits {
    // New edits are limited, but an older persisted note must never be silently
    // shortened just to fit this editor boundary.
    const val MAX_NOTE_LENGTH = 10_000
    const val MAX_PREFERENCE_KEY_LENGTH = 128
    const val MAX_PREFERENCE_VALUE_LENGTH = 4_096
    const val MAX_PREFERENCES = 128
    const val MAX_TOTAL_RECORDS = 118 + 118 + 128
    // Migrated data may exceed the new-edit quota. Limits are defined over the
    // actual UTF-8 bytes so decode, encode and SAF file reads cannot disagree.
    const val MAX_BACKUP_BYTES = 32 * 1024 * 1024
    const val MAX_STORED_NOTE_LENGTH = 8 * 1024 * 1024
    const val MAX_STORED_NOTE_BYTES = 8 * 1024 * 1024
    const val MAX_NEW_EDIT_NOTE_TEXT_BYTES = 4 * 1024 * 1024
    const val MAX_RESTORABLE_NOTE_DRAFT_LENGTH = 64 * 1024
}
