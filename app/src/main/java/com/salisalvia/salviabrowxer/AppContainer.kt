package com.salisalvia.salviabrowxer

import android.content.Context
import com.salisalvia.salviabrowxer.data.local.BrowserDatabase
import com.salisalvia.salviabrowxer.data.local.BrowserRepository
import com.salisalvia.salviabrowxer.data.local.PreferencesRepository

/**
 * Plain constructor-injection container (Wave 11). Replaces scattered
 * `BrowserDatabase.getInstance()` / `PreferencesRepository()` calls with a
 * single, testable owner. Not a DI framework — just a holder.
 */
class AppContainer(
    context: Context,
) {
    val database: BrowserDatabase = BrowserDatabase.getInstance(context)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(context)
    val browserRepository: BrowserRepository = BrowserRepository(database)
}
