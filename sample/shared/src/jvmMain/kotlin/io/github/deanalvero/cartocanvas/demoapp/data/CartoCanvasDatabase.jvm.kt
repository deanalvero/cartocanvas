package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File

actual fun createPlatformMapRepository(
    context: Any?
): MapRepository {
    val appDirectory = File(System.getProperty("user.home"), ".cartocanvas")
    appDirectory.mkdirs()

    val database = Room.databaseBuilder<CartoCanvasDatabase>(
        name = File(
            appDirectory,
            "cartocanvas.db"
        ).absolutePath
    )
        .setDriver(BundledSQLiteDriver())
        .build()

    return RoomMapRepository(database)
}