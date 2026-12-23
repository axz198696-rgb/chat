# VoicePulse • نبض الصوت

مشروع جديد ونظيف من الصفر (Clean-room) لتطبيق غرف دردشة نصية وصوتية، محادثات خاصة، هدايا افتراضية ومحفظة عملات، ملفات شخصية، ولوحة إشراف كاملة.

> **ملاحظة:** اسم `VoicePulse / نبض الصوت` والحزمة `com.voicepulse.app` هي أسماء مبدئية نظيفة يمكنك تغييرها بسهولة لاسم تطبيقك وعلامتك التجارية الخاصة.

## هيكل المشروع

```text
voicepulse/
├── android/            # تطبيق Android أصلي (Kotlin + Jetpack Compose + Material 3 + RTL)
├── server/             # خادم Node.js + Express + Socket.IO (غرف + DM + مقاعد مايك + إشارات WebRTC + هدايا + إشراف)
└── firebase/           # قواعد الأمان والفهارس لـ Firebase (Firestore + Storage) وكتالوج الهدايا
```

## الميزات المتوفرة

1. **غرف الدردشة والصوت العامة:** تصفية حسب الفئة، بحث، إنشاء غرفة جديدة، دخول/مغادرة.
2. **مقاعد المايك وإشارات WebRTC:** 8 مقاعد مايك في كل غرفة، جلوس/نزول، كتم/فتح المايك، قفل/فتح المقاعد، وتوجيه إشارات `webrtc:offer` / `webrtc:answer` / `webrtc:ice-candidate` عبر Socket.IO.
3. **المحادثات الخاصة (1 إلى 1):** صندوق وارد، قائمة أعضاء، ومحادثة خاصة مباشرة.
4. **الملف الشخصي والأصدقاء:** تعديل الاسم والحالة والنبذة، إدارة الأصدقاء، عرض الرصيد.
5. **المحفظة والهدايا الافتراضية:** رصيد عملات، مكافأة يومية، إرسال هدايا داخل الغرف بخصم/إضافة ذرّية من السيرفر، وسجل عمليات.
6. **لوحة الإشراف والصلاحيات:** أدوار (مالك / مشرف / عضو)، ترقية/إزالة مشرف (للمالك فقط)، كتم/فك كتم، طرد، حظر/فك حظر، إنزال من المايك، قفل المقاعد، وسجل تدقيق (`moderationLogs`).

## تشغيل خادم Node.js + Socket.IO

```bash
cd server
cp .env.example .env
npm install
npm test       # يشغّل اختبارات التكامل الشاملة
npm start      # يشغّل الخادم على http://localhost:4000
```

- في وضع التطوير (`AUTH_MODE=dev`) يقبل الخادم `uid` و`displayName` في المصافحة.
- في وضع الإنتاج (`AUTH_MODE=firebase`) يتحقق الخادم من Firebase ID Token عبر `firebase-admin` (يتطلب `npm install firebase-admin` وتعيين `FIREBASE_SERVICE_ACCOUNT_PATH`).

## إعداد وتشغيل تطبيق Android

افتح المجلد `android/` في Android Studio أو ابنه من سطر الأوامر:

```bash
cd android
gradle assembleDebug
```

### تفعيل Firebase (اختياري — جاهز للربط)
يعمل التطبيق فوراً بوضع **Demo المحلي** دون الحاجة لمفاتيح خارجية. لتفعيل Firebase الحقيقي:
1. أنشئ مشروعاً على [Firebase Console](https://console.firebase.google.com/) وفعّل **Authentication (Email/Password)** و**Firestore** و**Storage**.
2. نزّل ملف `google-services.json` وضعه داخل:
   `android/app/google-services.json`
   (موجود مثال في `android/app/google-services.json.example`).
   سيُطبَّق الـ plugin تلقائياً عند البناء وسيعمل التطبيق عبر `FirebaseRepository`.
3. انشر قواعد الأمان والفهارس من مجلد `firebase/`:
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes,storage
   ```

### تفعيل الصوت الحي (Native WebRTC Media)
نظام **مقاعد المايك + الإشارات (SDP/ICE)** جاهز ومُختبَر بالكامل عبر `SocketSignalingClient.kt` وخادم `server/src/socketHandlers.js`.
لربط مسار الصوت الفعلي للميكروفون في الإنتاج، أضف مكتبة WebRTC إلى `android/app/build.gradle.kts`:
```kotlin
implementation("io.getstream:stream-webrtc-android:1.2.2")
```
ثم اربط `PeerConnectionFactory` و`AudioTrack` داخل `VoiceEngine.kt` مستخدماً callbacks: `onWebRtcOffer` و`onWebRtcAnswer` و`onIceCandidate`.
