# 08 — iOS → Android API Map

A lookup table for when you hit an iOS concept in this spec (or in the Swift source) and need
the Android equivalent. Organised by area.

---

## Language & concurrency

| Swift | Kotlin |
|---|---|
| `async`/`await` | `suspend` functions |
| `Task { }` | `viewModelScope.launch { }` |
| `Task.detached { }` | `withContext(Dispatchers.Default) { }` |
| `withTaskGroup(of:)` | `coroutineScope { list.map { async { } }.awaitAll() }` |
| `@MainActor` | `Dispatchers.Main` (default in `viewModelScope`) |
| `actor` | A class with a `Mutex`, or confine to a single dispatcher |
| `Task.yield()` | `yield()` |
| `Task.sleep(for:)` | `delay()` |
| `@Observable` class | `ViewModel` + `StateFlow` |
| `weak var delegate` | Callback lambda, or nav-result channel |
| `protocol` + `Mock` impl | `interface` + fake impl |
| `enum` with associated values | `sealed class` / `sealed interface` |
| `struct` (value type) | `data class` |
| `guard let x = y else { return }` | `val x = y ?: return` |
| `if let` | `?.let { }` / smart cast |
| `Result` / `throws` | `runCatching` / `Result<T>` |
| `defer { }` | `try { } finally { }` |
| `UUID()` | `java.util.UUID.randomUUID()` |
| `Date()` / `.now` | `System.currentTimeMillis()` or `Instant.now()` |

## Strings & formatting

| iOS | Android |
|---|---|
| `LocalizedStringKey` / `"key".localized` | `stringResource(R.string.key)` |
| `Localizable.xcstrings` | `res/values/strings.xml` |
| `localizedStandardContains(_:)` | **No direct equivalent** — normalise (lowercase + NFD, strip combining marks) then `contains`. See [`09-behavior-contracts.md`](09-behavior-contracts.md) §B2 |
| `trimmingCharacters(in: .whitespaces)` | `String.trim()` |
| `components(separatedBy: .newlines)` | `String.lines()` / `lineSequence()` |
| `CharacterSet.letters` ∪ `.decimalDigits` | `Char.isLetterOrDigit()` |
| `%lld` in a format string | `%1$d` |
| `AttributedString` + `NSDataDetector` | `AnnotatedString` + `LinkAnnotation`, or `Linkify` |
| `.monospacedDigit()` | `fontFeatureSettings = "tnum"` |
| `Bundle.main` `CFBundleShortVersionString` / `CFBundleVersion` | `BuildConfig.VERSION_NAME` / `VERSION_CODE` |

## Persistence

| iOS | Android |
|---|---|
| SwiftData `@Model` | Room `@Entity` |
| `ModelContainer` / `ModelConfiguration` | `RoomDatabase` + builder |
| `ModelContext` | `@Dao` |
| `FetchDescriptor<T>` | `@Query` |
| `#Predicate { }` | SQL `WHERE` in `@Query` |
| `SortDescriptor(\.createdAt, order: .reverse)` | `ORDER BY createdAt DESC` |
| `@Relationship(deleteRule: .cascade)` | `@ForeignKey(onDelete = CASCADE)` |
| `@Attribute(.externalStorage)` | Write the file yourself; store the path |
| `context.insert` / `.delete` / `.save()` | `@Insert` / `@Delete` / `@Update` |
| `cloudKitDatabase: .automatic` | **Not ported** — see [`10-out-of-scope.md`](10-out-of-scope.md) |
| `UserDefaults` | DataStore (Preferences) |
| `NotificationCenter` observer | Room `Flow`, or `SharedFlow` |

## UI framework

| SwiftUI | Compose |
|---|---|
| `VStack` / `HStack` / `ZStack` | `Column` / `Row` / `Box` |
| `LazyVStack` / `LazyHStack` | `LazyColumn` / `LazyRow` |
| `LazyVGrid(columns:)` | `LazyVerticalGrid(GridCells.Fixed/Adaptive)` |
| `ScrollView` | `Modifier.verticalScroll` or `LazyColumn` |
| `List` + `Section` | `LazyColumn` with headers |
| `Spacer()` | `Spacer(Modifier.weight(1f))` |
| `Divider()` | `HorizontalDivider()` |
| `Text` | `Text` |
| `TextField` | `TextField` / `OutlinedTextField` |
| `TextEditor` | `TextField(singleLine = false, minLines = …)` |
| `Image(uiImage:)` | `Image(bitmap =)` / Coil `AsyncImage` |
| `Button` | `Button` / `IconButton` / `Modifier.clickable` |
| `Picker(.segmented)` | `SingleChoiceSegmentedButtonRow` |
| `ProgressView()` | `CircularProgressIndicator()` |
| `TabView` (tabs) | `NavigationBar` + `NavigationBarItem` |
| `TabView(.page)` | `HorizontalPager` |
| `NavigationStack(path:)` | `NavHost` |
| `navigationDestination(for:)` | `composable<Route> { }` |
| `.sheet` | `ModalBottomSheet` |
| `.fullScreenCover` | `Dialog(usePlatformDefaultWidth = false)` |
| `.alert` | `AlertDialog` |
| `.presentationDetents` | `sheetState` / `SheetValue` |
| `@State` | `remember { mutableStateOf() }` |
| `@Binding` | value + `onValueChange` lambda |
| `@Bindable` | `collectAsStateWithLifecycle()` + events |
| `@Environment(\.dismiss)` | `navController.popBackStack()` / `onDismiss` lambda |
| `.onAppear` | `LaunchedEffect(Unit)` |
| `.task(id:)` | `LaunchedEffect(key)` |
| `.onChange(of:)` | `LaunchedEffect(value)` / `snapshotFlow` |
| `ViewModifier` | Extension function returning `Modifier`, or a wrapper composable |
| `Layout` protocol (`FlowLayout`) | `FlowRow` (built-in) |
| `.containerRelativeFrame(.horizontal)` | `Modifier.fillMaxWidth()` inside a pager |
| `GeometryReader` | `Modifier.onSizeChanged` / `BoxWithConstraints` |
| `horizontalSizeClass` | `WindowWidthSizeClass` |

## Styling

| SwiftUI | Compose |
|---|---|
| `.foregroundStyle(c)` | `color =` / `tint =` |
| `.background(c)` | `Modifier.background(c)` |
| `.clipShape(.rect(cornerRadius: r))` | `Modifier.clip(RoundedCornerShape(r.dp))` |
| `.clipShape(Capsule())` | `Modifier.clip(CircleShape)` |
| `.overlay { RoundedRectangle().stroke() }` | `Modifier.border(w, color, shape)` |
| `.shadow(color:radius:x:y:)` | `Modifier.shadow(elevation, shape, spotColor =)` |
| `LinearGradient(colors:startPoint:endPoint:)` | `Brush.linearGradient(colors, start, end)` |
| `.padding(.horizontal, 16)` | `Modifier.padding(horizontal = 16.dp)` |
| `.frame(maxWidth: .infinity)` | `Modifier.fillMaxWidth()` |
| `.aspectRatio(1, contentMode: .fit)` | `Modifier.aspectRatio(1f)` |
| `contentMode: .fill` | `ContentScale.Crop` |
| `contentMode: .fit` | `ContentScale.Fit` |
| `.lineLimit(2)` | `maxLines = 2` |
| `.opacity(x)` | `Modifier.alpha(x)` |
| `.disabled(x)` | `enabled = !x` |
| `.ultraThinMaterial` | `Modifier.blur()` + translucent fill, or a scrim |
| `.textSelection(.enabled)` | `SelectionContainer { }` |
| Dynamic Type | `sp` units + don't disable scaling |

## Images & media

| iOS | Android |
|---|---|
| `UIImage` | `Bitmap` (or a `Uri`/`File` reference) |
| `CGImage` | `Bitmap` |
| `PhotosPicker` / `PhotosPickerItem` | `ActivityResultContracts.PickMultipleVisualMedia` |
| `UIImagePickerController(.camera)` | CameraX, or `ActivityResultContracts.TakePicture` |
| `NSCache<NSString, UIImage>` | Coil's built-in memory/disk cache |
| `CGImageDestination` + `.heic`/`.jpeg` | `Bitmap.compress(HEIC \| JPEG, quality, stream)` |
| `kCGImageDestinationLossyCompressionQuality = 0.4` | `quality = 40` |
| `UIImage.normalizedOrientation()` | `ExifInterface` rotation → `Matrix` + `Bitmap.createBitmap` |
| `CGImagePropertyOrientation` | `ExifInterface.TAG_ORIENTATION` |
| Manual `CGContext` downsample | `BitmapFactory.Options.inSampleSize` then exact `Bitmap.createScaledBitmap`, or Coil's `size()` |
| `ImageRenderer` | `Canvas` + `Bitmap` |
| `.zoomable(min:max:)` (custom) | `Modifier.transformable` + `graphicsLayer`, clamp `1f..5f` |

## OCR — read [`05-ocr-ingredient-scanning.md`](05-ocr-ingredient-scanning.md)

| iOS Vision | Android ML Kit |
|---|---|
| `VNRecognizeTextRequest` | `TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)` |
| `VNImageRequestHandler(cgImage:orientation:)` | `InputImage.fromBitmap(bitmap, rotationDegrees)` |
| `request.recognitionLevel = .accurate` | Default on-device model |
| `request.usesLanguageCorrection = true` | Built in, not configurable |
| `request.recognitionLanguages = [...]` | Script-based: use the **Latin** recognizer for en + cs |
| **`request.regionOfInterest = roi`** | ⚠️ **No equivalent — crop the bitmap instead.** Also drop the Y-axis flip. |
| `request.results` → `VNRecognizedTextObservation` | `Text.textBlocks` → `.lines` |
| `observation.topCandidates(1).first?.string` | `line.text` |
| `try handler.perform([request])` | `recognizer.process(image).await()` |

## Platform services

| iOS | Android |
|---|---|
| `@Environment(\.requestReview)` (StoreKit) | Play In-App Review (`ReviewManagerFactory`) |
| StoreKit 2 purchases | *(not ported)* |
| `NSCameraUsageDescription` (Info.plist) | `<uses-permission CAMERA>` + runtime request |
| `Info.plist` | `AndroidManifest.xml` + `build.gradle.kts` |
| `UIUserInterfaceStyle = Light` | Light-only theme, `forceDarkAllowed = false` |
| `NSPersistentStoreRemoteChange` | *(not ported)* |
| App Groups / Keychain | *(not used)* |

## Testing

| iOS | Android |
|---|---|
| Swift Testing `@Suite` | JUnit 5 `@Nested` / test class |
| `@Test("name")` | `@Test @DisplayName("name")` |
| `#expect(x == y)` | `assertEquals(y, x)` / `assertThat(x).isEqualTo(y)` |
| `@MainActor` test | `runTest` + `Dispatchers.setMain(StandardTestDispatcher())` |
| `Mock*` classes in the app target | Fakes in `src/test` |
| SwiftUI `#Preview` | `@Preview @Composable` |

## Things with no clean equivalent — build or replace

| iOS thing | What to do |
|---|---|
| `Coordinator` + `NavigationPath` | Replace with Navigation Compose. **Don't port the pattern.** |
| `ViewFactory` | Replace with Hilt `hiltViewModel()` at each destination. |
| `PhotoManager` + 4 strategy classes | Replace with a single photo-state list. See [`03-architecture.md`](03-architecture.md). |
| `RecipeFormViewModel` base + 2 subclasses | Collapse into one ViewModel with a `mode` flag. |
| `ShoppingManager`'s text-keyed tick map | Key ticks by `ingredients.id` instead. See [`02-data-model.md`](02-data-model.md). |
| `ResizableRectView` / `Corner` | **Must be built by hand** — no equivalent. Spec in [`05-ocr-ingredient-scanning.md`](05-ocr-ingredient-scanning.md). |
| `Shimmer` modifier | Animated gradient brush, or a library. |
| `FlowLayout` custom `Layout` | Use `FlowRow`. |
| `frying.pan.fill` SF Symbol | Export the glyph from iOS, or substitute `Restaurant`. |
| `RecipePhoto.asDTO()` / `RecipePhotoDTO` | Unnecessary — it exists to cross Swift actor boundaries. Kotlin data classes are already safe to pass. |
