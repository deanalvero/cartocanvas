package io.github.deanalvero.cartocanvas.demoapp.data

import kotlinx.cinterop.ExperimentalForeignApi

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSHomeDirectory

@OptIn(ExperimentalForeignApi::class)
actual fun createPlatformMapRepository(
    context: Any?
): MapRepository {

    val supportDirectory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null
    )?.path ?: "${NSHomeDirectory()}/Library/Application Support"

    val appDirectory = "$supportDirectory/CartoCanvas"

    NSFileManager.defaultManager.createDirectoryAtPath(
        path = appDirectory,
        withIntermediateDirectories = true,
        attributes = null,
        error = null
    )

    val database = Room.databaseBuilder<CartoCanvasDatabase>(
        name = "$appDirectory/cartocanvas.db"
    )
        .setDriver(BundledSQLiteDriver())
        .build()

    return RoomMapRepository(database)
}