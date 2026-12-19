# CarMind — دستور المشروع والقواعد المعمارية (Project Constitution)

## 1. هوية المشروع (Project Identity)
- **اسم التطبيق**: CarMind
- **معرّف الحزمة (`applicationId` & `namespace`)**: `com.hussain.carmind`
- **التقنيات الأساسية**: Kotlin + Jetpack Compose + Material 3 + Gradle Kotlin DSL (`libs.versions.toml`)
- **نطاق الـ SDK**: `minSdk = 26` (Android 8.0) | `targetSdk = 35` (Android 15)

---

## 2. القواعد المعمارية الصارمة (Non-Negotiable Rules)

### القاعدة 1: MVVM نظيف بدون Hilt (Clean MVVM — Manual DI)
- **يُمنع استخدام Hilt أو Dagger أو Koin** أو أي إطار حقن اعتماديات يعتمد على توليد الشيفرة بالمعالجات (`kapt` / `ksp`) ما لم يُطلب صراحةً.
- يُدار حقن الاعتماديات يدوياً وبوضوح عبر حاوية التطبيق `AppContainer` داخل `CarMindApplication` مع مصانع `ViewModelProvider.Factory` (أو `viewModelFactory`).
- **تدفق بيانات أحادي الاتجاه (UDF)**:
  - طبقة الـ UI ترسل أحداث/أوامر (`UiAction` / `Intent`) إلى `ViewModel`.
  - طبقة `ViewModel` تتعامل مع واجهات طبقة النطاق والبيانات (`ObdEngine`, `UserPreferencesRepository`) ولا تستورد أو تحتفظ بأي مرجع لـ `Context` أو `Activity` أو `BluetoothSocket`.
  - تُعرض الحالة عبر `StateFlow<UiState>` وتُجمع في Compose باستخدام `collectAsStateWithLifecycle()`.

### القاعدة 2: لغة عربية أصلية واتجاه RTL (`Arabic-First RTL`)
- الواجهة والنصوص التشخيصية ورسائل الحالة والأخطاء للمستخدم تكون **باللغة العربية الفصحى الواضحة والمختصرة** مع تفعيل `android:supportsRtl="true"` واتجاه تخطيط `LayoutDirection.Rtl`.
- الأرقام التقنية والوحدات والرموز القياسية (`RPM`, `km/h`, `°C`, `V`, `g/s`, `km/L`, `%`, وأكواد الأعطال مثل `P0171`، وعناوين MAC) يجب عزل اتجاهها بوضوح (LTR isolation / `BidiFormatter`) داخل النصوص العربية حتى لا تنقلب علامة السالب في `STFT` / `LTFT` مثل `-3.5%`.
- يجب فصل منطق الأخطاء في النطاق (`ObdError` sealed interface) عن النصوص؛ وتقوم طبقة العرض بترجمة `ObdError` إلى رسائل عربية واضحة.

### القاعدة 3: الوضع الداكن المخصص للسيارة (Automotive Dark Mode)
- التطبيق مخصص للاستخدام داخل السيارة وعلى شاشات السيارات (Android Head Units) والقيادة الليلية.
- **الالتزام الدائم بالوضع الداكن (Dark Theme)** عالي التباين ومنخفض التوهج (أسطح داكنة عميقة مناسبة لشاشات OLED / IPS في السيارة)، مع تعطيل `dynamicColor` حتى لا تتغير ألوان التحذيرات الحرجة تبعاً لخلفية النظام.
- ألوان الحالة المخصصة للسيارة (أخضر للوضع الطبيعي، كهرماني للتحذير، أحمر للخطر مثل ارتفاع حرارة المحرك `CoolantTemp` أو ضعف البطارية `BatteryVoltage`) يجب أن تبقى ثابتة وواضحة تحت جميع الظروف.
- تصميم عناصر تفاعلية كبيرة وسهلة اللمس أثناء القيادة (حد أدنى `48dp`–`56dp` للأزرار) وخطوط رقمية كبيرة (`tabular numerals`) لقيم القياس الحية.

### القاعدة 4: كل عمليات الـ I/O على `Dispatchers.IO` حصراً
- **كل عملية إدخال/إخراج أو حجب (Blocking I/O)** يجب أن تعمل حصراً على `Dispatchers.IO` (عبر `DispatcherProvider.io`):
  - اتصال `BluetoothSocket` (RFCOMM / SPP) والقراءة والكتابة وإغلاق المقابس.
  - البحث المباشر عن أجهزة البلوتوث (`startDiscovery`) واستعلام الأجهزة المقترنة.
  - قراءة وكتابة `DataStore<Preferences>`.
  - أي طلبات شبكة مستقبلية (AI / سحابة) أو تصدير سجلات أو ملفات.
- يُمنع منعاً باتاً تنفيذ أي عملية Bluetooth I/O أو `Thread.sleep` أو انتظار مقبس على `Dispatchers.Main`.
- استخدام `Mutex` لحماية تغييرات حالة الاتصال ومنع تداخل المقابس عند إعادة الاتصال السريع.

---

## 3. البنية التحتية الحالية (Backend & Core Contracts)

تم بناء الأساس والـ Backend الجاهز للربط مع طبقة الـ ViewModel والواجهة:

- **توزيع الـ Dispatchers وحاوية التطبيق (`core` / `di`)**:
  - `com.hussain.carmind.core.coroutines.DispatcherProvider` و `DefaultDispatcherProvider`
  - `com.hussain.carmind.di.AppContainer` و `DefaultAppContainer`
  - `com.hussain.carmind.CarMindApplication` (مسجلة في `AndroidManifest.xml`)
- **نماذج النطاق وواجهة الـ OBD (`domain`)**:
  - `com.hussain.carmind.domain.model.VehicleTelemetry`:
    - `rpm: Int` (دورات المحرك RPM — `PID 010C`)
    - `speed: Int` (السرعة km/h — `PID 010D`)
    - `coolantTemp: Int` (حرارة سائل التبريد °C — `PID 0105`)
    - `stft: Float` (معامل تصحيح الوقود قصير المدى % — `PID 0106`)
    - `ltft: Float` (معامل تصحيح الوقود طويل المدى % — `PID 0107`)
    - `maf: Float` (تدفق كتلة الهواء g/s — `PID 0110`)
    - `batteryVoltage: Float` (جهد البطارية V — `ATRV` / `PID 0142`)
    - `fuelEconomy: Float` (اقتصاد الوقود اللحظي `km/L` المحسوب من `maf` و`speed`؛ يساوي `0f` عند التوقف، وللتحويل إلى `L/100km` عند `fuelEconomy > 0f` يُستخدم `100f / fuelEconomy`)
    - `timestampMillis: Long`
  - `com.hussain.carmind.domain.obd.ObdEngine`: الواجهة الموحدة لمحركات القراءة (`connectionState`, `telemetry`, `discoveredDevices`, `isDiscovering`, `startDeviceDiscovery`, `stopDeviceDiscovery`, `connect`, `disconnect`, `sendRawCommand`, `release`).
  - `com.hussain.carmind.domain.obd.ObdConnectionState`, `ObdDevice`, `ObdError`.
- **تطبيقات محرك الـ OBD (`data/obd`)**:
  - `MockObdEngine`: محاكاة فيزيائية متصلة وسلسة لدورات قيادة واقعية (تشغيل هادئ، تسارع، قيادة سريعة، تباطؤ مع قطع الوقود، توقف) للاختبار في المنزل، مع دعم استجابة الأوامر الخام.
  - `BluetoothObdEngine`: اتصال Bluetooth Classic SPP (`00001101-0000-1000-8000-00805F9B34FB`) متوافق مع **Vgate vLinker FS** و **ELM327**، ينفّذ تسلسل التهيئة الكامل (`ATZ`, `ATE0`, `ATL0`, `ATS0`, `ATH0`, `ATAT2`, `ATSP0`)، ويدعم البحث المباشر عن الأجهزة عبر `BroadcastReceiver`، مع آلية **RFCOMM Fallback من 3 مستويات** (Secure SPP -> Insecure SPP -> Reflection `createRfcommSocket(channel)` / `createInsecureRfcommSocket(channel)`) لضمان التوافق مع شاشات السيارات الصينية.
  - `Elm327Protocol`, `ObdPidParser`, `FuelEconomyCalculator`, `ObdPermissions`: محللات بروتوكول وأدوات حسابية نقية ومساعدات الصلاحيات حسب إصدار أندرويد.
- **تخزين الإعدادات (`data/preferences`)**:
  - `UserPreferencesRepository` و `DataStoreUserPreferencesRepository` باستخدام `androidx.datastore:datastore-preferences` على `Dispatchers.IO`.
- **الصلاحيات في `AndroidManifest.xml`**:
  - صلاحيات البلوتوث القديمة (`BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` حتى `maxSdkVersion="30"`).
  - صلاحيات أندرويد 12+ (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` مع `neverForLocation`).
  - الإنترنت والشبكة (`INTERNET`, `ACCESS_NETWORK_STATE`).
  - خدمة الخلفية الأمامية (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `POST_NOTIFICATIONS`).

---

## 4. إرشادات للوكيل التالي (UI & ViewModel Engineer)
- لا تنشئ شاشات بلغة إنجليزية افتراضية؛ اجعل كل واجهات CarMind عربية RTL مع عزل وحدات القياس الإنجليزية رقمياً.
- اربط الشاشات بالمحرك عبر `AppContainer.obdEngineFor(mode)` (أو `mockObdEngine` / `bluetoothObdEngine`) وبإعدادات المستخدم عبر `AppContainer.userPreferencesRepository`.
- تأكد من طلب صلاحيات البلوتوث المناسبة لنسخة النظام عبر `ObdPermissions.requiredBluetoothPermissions()` قبل استدعاء `startDeviceDiscovery()` أو `connect()` في وضع البلوتوث.
