package io.github.deanalvero.cartocanvas.demoapp.data

actual fun createPlatformMapRepository(
    context: Any?
): MapRepository {
    return InMemoryMapRepository()
}