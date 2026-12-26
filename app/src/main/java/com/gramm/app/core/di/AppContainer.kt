package com.gramm.app.core.di

import android.content.Context
import com.gramm.app.core.security.KeystoreCryptoManager
import com.gramm.app.data.export.DataExportAndBackupManager
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.remote.ExternalFoodSource
import com.gramm.app.data.remote.OpenFoodFactsClient
import com.gramm.app.data.repository.GrammRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: GrammDatabase by lazy { GrammDatabase.create(appContext) }
    val cryptoManager: KeystoreCryptoManager by lazy { KeystoreCryptoManager(appContext) }
    val externalFoodSource: ExternalFoodSource by lazy { OpenFoodFactsClient() }
    val exportManager: DataExportAndBackupManager by lazy { DataExportAndBackupManager(appContext, database) }

    val repository: GrammRepository by lazy {
        GrammRepository(
            context = appContext,
            db = database,
            externalFoodSource = externalFoodSource,
            cryptoManager = cryptoManager,
            exportManager = exportManager
        )
    }
}
