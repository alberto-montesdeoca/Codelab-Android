package com.example.cookbook.domain.model

/**
 * Thrown by [com.example.cookbook.domain.repository.RecipeRepository] when the local database
 * cannot be read or written. [cause] is the storage failure. Callers catch this type only, so a
 * programming error still surfaces as a crash.
 */
class RecipeStorageException(cause: Throwable) : Exception(cause)
