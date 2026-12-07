# CartoCanvas

A Kotlin Multiplatform map canvas (Android, iOS, Desktop, Web) that draws OpenStreetMap raster tiles and 3D shapes with Compose. Rendering and editing are separate modules, and shapes are an open model: built-in or your own.

| Module | Depends on | What it is |
| --- | --- | --- |
| `:cartocanvas-core` | nothing | Pure Kotlin: `GeoCoordinate`, `CameraPosition`, `MapProjection`, tile math, `Geometry3D` and meshes. No Compose. |
| `:cartocanvas` | core, Compose | The renderer: `CartoCanvas`, `CameraState`, `TileLayer`, `ShapeLayer`, `ShapeRenderer`. Contains no editing code. |
| `:cartocanvas-editor` | renderer | Opt-in editing: `ShapeEditorLayer`, `ShapeEditorState`, `ShapeEdit`. |
| `:cartocanvas-tiles-ktor` | renderer, Ktor | The default `TileLoader` (`KtorTileLoader`). |

A map that only displays things never links the editor:

```kotlin
val camera = rememberCameraState(CameraPosition(GeoCoordinate(30.36, -97.74), zoom = 16.5))

CartoCanvas(camera, Modifier.fillMaxSize()) {
    TileLayer(OsmTileSource(userAgent = "MyApp/1.0 (me@example.com)"), tileLoader)
    ShapeLayer(shapes)                                             // List<Shape3D>, owned by you
    if (editing) ShapeEditorLayer(shapes, editor, onEdit, newId)   // from :cartocanvas-editor
}
```

Custom shapes implement one method (`Geometry3D.createMesh()`), custom looks implement `ShapeRenderer`.

Identify your app with its own User-Agent (`OsmTileSource` requires one) and do not ship a heavily used app on it.

### Library tests

`./gradlew :cartocanvas-core:jvmTest :cartocanvas:jvmTest :cartocanvas-editor:jvmTest :cartocanvas-tiles-ktor:jvmTest`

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
