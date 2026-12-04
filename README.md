# MOO POS Android

Native Kotlin / Jetpack Compose teller and stock-taking app for `..\POSServices`. Android is **not a WebView** and does not connect directly to PostgreSQL. Web and Android use the same authorization, stock, quote, receipt, till and profit APIs.

## App identity and launcher themes

The Android launcher, sign-in screen and signed-in header use **MOO POS**, defined once in `app\src\main\res\values\strings.xml`. The shopping bag, receipt lines and paid checkmark represent retail checkout. Separate adaptive foreground/background layers support circular, rounded-square and other launcher masks on Android 8+. Android 13+ also receives a dedicated monochrome silhouette with transparent receipt/checkmark details so supported launchers can tint the icon to the user's wallpaper and light/dark theme. Enable **Themed icons** in the device's wallpaper settings where supported; other launchers retain the high-contrast full-color icon.

The application ID remains `com.mogada.pos`: installing an update with the same signing key preserves the existing app's server settings, preferences and encrypted recovery data. Do not uninstall or clear app data to update the name/icon. The configured merchant/store name is independent of the app name; backend and web branding are unchanged.

## Build and install

Requirements: Android Studio with JDK 21, Android SDK platform 36, Build Tools 36.0.0 and platform-tools. Minimum device Android 8 (API 26), target/compile API 36. Google Play services are needed only for the optional Google Code Scanner; manual/keyboard-scanner search still works without it.

Open this folder in Android Studio, allow SDK installation, and select the `app` debug configuration. Or from PowerShell with `ANDROID_HOME` pointing at your installed SDK:

```powershell
Set-Location Q:\src\mogada\POS\POSAndroid
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug spotlessCheck
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

The included wrapper uses Gradle 8.13; AGP 8.13.2, Kotlin 2.2.21 and Compose BOM 2025.11.01 are pinned as a compatible baseline. Lint treats actual warnings as errors; dependency-update notifications remain informational rather than forcing untested major upgrades. `spotlessApply` formats Kotlin/Kotlin Gradle files; `spotlessCheck` validates formatting.

Release builds are minified, reject cleartext HTTP, and require your own signing configuration/keystore. No signing secrets are supplied. Do not distribute the debug APK as a signed production release.

## Connect to the store

Start the combined web/backend image using `..\POSServices\README.md`. On the Android login screen set the **server origin**, without `/api`, credentials or another path:

| Device | Debug server address |
| --- | --- |
| Standard Android emulator | `http://10.0.2.2:8080` |
| USB device with `adb reverse tcp:8080 tcp:8080` | `http://127.0.0.1:8080` |
| Real deployment/device | `https://your-store-host` with a trusted certificate |

The Compose stack binds its port to host localhost by default. A phone cannot reach that via the host's LAN IP without deliberate network/TLS configuration. Debug cleartext is allowed only for emulator/local forwarding hosts. Release accepts HTTPS only; certificate verification is never disabled. Do not expose a database port to the phone.

Sign in using an individual account created through web Team access. The initial server owner is `admin` unless configured otherwise. Server session expiry/disable/logout/password change is authoritative. Passwords are not retained by the client.

## Appearance

Open **Appearance settings** on the sign-in screen or the palette icon in the signed-in top bar. Select **Light mode** or **Dark mode**; changes apply immediately to every screen and dialog, including system-bar icon contrast. The preference is saved on this device independently of login and survives app restarts/sign-out. Light mode remains the default. No server request or permission is needed to change appearance.

## Implemented mobile workflows

For a forgotten password, an ADMIN uses **web Team access -> Reset password**, re-enters their own administrator password, and privately shares the generated temporary password. It expires after **24 hours** and immediately replaces the old password/revokes sessions. Sign in on Android with it; the app presents **Set your new password** before loading settings/catalog/tills or exposing command recovery. Enter the temporary password and a different 12-72-character private password (at most 72 UTF-8 bytes), confirm it, then sign in again. The backend enforces this gate for both native and web sessions. Password fields use memory only, not saved-state storage, logs or pending-command storage.

Pending financial requests remain encrypted and recoverable by the original operator/server after signing in with the new password. Do not clear application data to recover access. Administrators cannot self-reset through this action; ask another ADMIN or change a known password on web Workspace settings. There is no email/SMS or sole-owner break-glass recovery yet, and changing the bootstrap password does not reset existing users.

| Feature | Behaviour |
| --- | --- |
| Catalog | Debounced, paginated ID/SKU/barcode/name search; stock/reorder warnings; manual, keyboard-wedge or optional camera scan |
| Basket | Add/remove items, validated fractional quantity editing; server-calculated tax/total; authoritative stock/price check at payment |
| Payment | Cash/change; split cash/card/mobile; explicit external references and external-success confirmation; encrypted command recovery |
| Receipts | Completed/last recovered receipt, latest 25 authorized sales, view/share receipt text; full print/history/returns are on the web |
| Till | Choose register, opening float, expected cash, counted close, variance explanation |
| Inventory | Receive one product at actual unit buying cost; capture one-product versioned count for later manager approval |
| Reports | Today/week/month presets plus inclusive date pickers (maximum 366 days); weekly/monthly line charts for sales, COGS, gross profit and net tax, expandable exact period data; valuation/loss and product profitability |
| Access | Server roles control visible tabs and every API permission; cashier cost/profit access remains blocked by the backend |

ADMIN/MANAGER have shop, basket, inventory, till and reports; recent receipts are also available from the header. CASHIER has shop/basket/till/receipts. INVENTORY has stock receiving/count capture. AUDITOR has read-only reports. Product/supplier/order administration, bulk/multi-line receiving/freight, count approval, write-offs, refunds, paid-in/out/safe-drops, team/password administration and exports use the more complete web workspace in this first release.

**Electronic payments are not charged by this app.** Verify success on the provider/terminal, enter its unique reference, then confirm recording. No PAN/CVV is collected. Do not retry the external provider charge to recover a missing POS response.

## Package organization

Root package: `com.mogada.pos`.

```text
core/network        HTTPS/HTTP policy, OkHttp transport, structured API errors
core/security       Android Keystore AES-GCM persistent vault
data/remote         explicit JSON-to-DTO mapping, decimal conversion
data/repository     API calls, session lifecycle, idempotent command recovery
domain/model        typed store/product/till/cart/receipt/report models, input rules
features/auth       native sign-in and mandatory temporary-password change
features/catalog    catalog, camera scan, receiving and count dialogs
features/checkout   basket, quantity editing, split-tender confirmation
features/till       opening and counted closing
features/sales      receipts and sharing
features/reports    store and product profit
ui                  ViewModel/StateFlow orchestration, application navigation
ui/components       reusable fields, cards, messages, value rows, date picker, financial chart
ui/theme            shared Material 3 palette
```

The repository isolates HTTP/storage, explicit mappers avoid reflection-based DTO coupling, a ViewModel exposes immutable state, and feature composables render that state. `BigDecimal` is used for quantity/money input and JSON conversion. Cart and report totals are never derived as authoritative `Double` accounting on the device. Changes to backend DTOs must be reflected in the mappers and tests.

## Recovery and storage

The bearer session and exact pending mutation (body/path/key/operator/server) are encrypted with an AES-GCM key held by Android Keystore. Backup/cloud/device-transfer rules exclude the vault; ciphertext copied to another device cannot be decrypted without the original key. No HTTP body/token logging interceptors are installed. Redirects are disabled to avoid sending credentials to an unintended origin.

Before any sale/stock/till command, durable storage must commit successfully. If the connection fails or the app is killed after sending, the same operator/server can **Recover request** using the original idempotency key. A committed sale's receipt is stored before the pending command is cleared. Other mutations stay locked until recovery. The server either returns the original response or posts once; it rejects changed content under the same key.

Do not uninstall, clear app data or rotate the device key with an unresolved command. Reconcile against server receipts/tills with a manager first. Logging out does not discard a pending request, and another operator cannot overwrite it. A session expiring during recovery requires signing in again as the original operator. Ordinary unsubmitted baskets are in memory only and are lost after process death; they are not sales or stock reservations. Web held-cart drafts are not synchronized to Android.

Selling is **online-only**. Displayed stock can become stale; the server arbitrates concurrent tills. A quote is not a stock reservation. Returns on the web reverse original historical revenue/tax/cost, not today's prices; later restocking does not rewrite product profit. Gross profit excludes operating expenses.

Report charts use server-calculated decimal buckets: Monday-Sunday weeks or calendar months, clipped to selected boundary dates, zero-filled for no activity, with returns on their occurrence date in the store timezone. Canvas coordinates alone are approximate display values; expandable data retains the server `BigDecimal` amounts. Chart line colors and dash patterns distinguish the four measures. An explicit refresh control allows retrying a failed report request.

## Validation and current limits

The debug APK build, JVM unit tests and Android lint are validation targets. Input tests cover fractional-stock precision, negative/oversized quantities, sub-cent/non-finite tender input and zero-valued opening floats. Local HTTP contract tests cover bearer/idempotency headers, decimal payloads, absent tills, explicit conflicts and uncertain server failures. Device/emulator camera, printer, payment-terminal and real provider certification require separate hardware testing; they are not implied by an APK build.

The optional scanner downloads Google Play services' barcode UI on first use and needs a supported/up-to-date device. If unavailable, use manual entry or a keyboard scanner. No custom camera permission is required for Google Code Scanner. Receipt sharing sends text only after the user chooses the Android share action; PDF/thermal printing is provided by the web browser workflow, not a native driver.

Offline sales, integrated gateways, fiscal certification, multi-store, expiry/serial tracking and customer credit/loyalty remain roadmap items. Server configuration, financial rules, API/OpenAPI, role matrix and backup/restore are documented in `..\POSServices\README.md`.
