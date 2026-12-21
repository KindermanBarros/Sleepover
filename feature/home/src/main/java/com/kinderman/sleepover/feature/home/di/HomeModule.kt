package com.kinderman.sleepover.feature.home.di

import android.app.Application
import androidx.room.Room
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.kinderman.sleepover.feature.home.data.*
import com.kinderman.sleepover.feature.home.navigation.HomeRoute
import com.kinderman.sleepover.feature.home.ui.HomeScreen
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
fun homeModule(app: Application, clientId: String, omdb: String, token: () -> String) = module {
    val catalog = lazy {
        FirebaseFirestore.getInstance().firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
        val database = Room.databaseBuilder(app, CatalogDatabase::class.java, "catalog.db").build()
        Catalog(database.cache(), token(), omdb)
    }
    navigation<HomeRoute> {
        HomeScreen(clientId, catalog)
    }
}
