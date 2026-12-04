package io.github.deanalvero.cartocanvas.demoapp

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
