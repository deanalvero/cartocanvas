package io.github.deanalvero.cartocanvas.demoapp.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

import java.io.File

actual fun createPlatformMapRepository(
    context: Any?
): MapRepository {

    val appContext = (context as? Context)
        ?.applicationContext
        ?: error("Android Context is required")

    val databaseFile: File = appContext.getDatabasePath("cartocanvas.db")

    databaseFile.parentFile?.mkdirs()

    val database = Room.databaseBuilder<CartoCanvasDatabase>(
        context = appContext,
        name = databaseFile.absolutePath
    )
        .setDriver(BundledSQLiteDriver())
        .build()

    return RoomMapRepository(database)
}