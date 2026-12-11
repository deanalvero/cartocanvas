# CartoCanvas

A Kotlin Multiplatform + Compose Multiplatform map canvas (Android, iOS, Desktop, Web) that draws OpenStreetMap raster tiles and 3D shapes with Compose.

## Dependency
Add the dependency to your build.gradle. Replace version with what is available [here](https://central.sonatype.com/artifact/io.github.deanalvero/cartocanvas/versions).
```
implementation("io.github.deanalvero:cartocanvas:<version>")
```

## Usage

```kotlin
val camera = rememberCameraState(
  initialPosition = CameraPosition(
    center = GeoCoordinate(
      latitude = 30.36,
      longitude = -97.74
    ),
    zoom = 16.5
  )
)
val tileLoader = KtorTileLoader()
CartoCanvas(camera, Modifier.fillMaxSize()) {
  TileLayer(
    source = OsmTileSource(userAgent = "YourAppNameHere/1.0"),
    loader = tileLoader
  )
  // optional: ShapeLayer(shapes = shapes)
  // optional: if (editing) ShapeEditorLayer(shapes, editor, onEdit, newId)
}
```

Custom shapes implement one method (`Geometry3D.createMesh()`), custom looks implement `ShapeRenderer`.

Identify your app with its own User-Agent (`OsmTileSource` requires one) and do not ship a heavily used app on it.

This is intended for personal apps. If you have a heavily used app, check out other OSM-based tile providers.

### Library tests

`./gradlew :cartocanvas:jvmTest`

---

### Running the apps

Try the demo app on your Web browser at [https://deanalvero.github.io/cartocanvas/](https://deanalvero.github.io/cartocanvas/). Alternatively, you can run the Android, iOS, Web and Desktop builds locally by following the instructions below.

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :sample:androidApp:assembleDebug`
- Desktop app:
  - Hot reload: `./gradlew :sample:desktopApp:hotRun --auto`
  - Standard run: `./gradlew :sample:desktopApp:run`
- Web app:
  - Wasm target (faster, modern browsers): `./gradlew :sample:webApp:wasmJsBrowserDevelopmentRun`
  - JS target (slower, supports older browsers): `./gradlew :sample:webApp:jsBrowserDevelopmentRun`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :sample:shared:testAndroidHostTest`
- Desktop tests (including ViewModel lifecycle tests): `./gradlew :sample:shared:jvmTest`
- Web tests:
  - Wasm target: `./gradlew :sample:shared:wasmJsTest`
  - JS target: `./gradlew :sample:shared:jsTest`
- iOS tests: `./gradlew :sample:shared:iosSimulatorArm64Test`

---
## Notes
Enjoy!
