# Chat • غرف الدردشة

تطبيق غرف دردشة نصية (بحد أقصى **25 شخصاً في كل غرفة**)، محادثات خاصة، هدايا افتراضية ومحفظة عملات، ملفات شخصية، ولوحة إشراف كاملة.

- **تحميل آخر إصدار (v1.1.0 Debug APK):** https://raw.githubusercontent.com/axz198696-rgb/chat/main/releases/chat-v1.1.0-debug.apk

## هيكل المشروع

```text
├── android/            # تطبيق Android أصلي (Kotlin + Jetpack Compose + Material 3 + RTL)
├── server/             # خادم Node.js + Express + Socket.IO (غرف نصية بحد 25 + DM + هدايا + إشراف)
├── firebase/           # قواعد الأمان والفهارس لـ Firebase (Firestore + Storage) وكتالوج الهدايا
└── releases/           # ملفات APK المبنية للتحميل المباشر
```

## الميزات المتوفرة

1. **غرف الدردشة النصية العامة (حد أقصى 25 شخص):** تصفية حسب الفئة، بحث، إنشاء غرفة جديدة، عدّاد سعة `X/25` ومؤشر «ممتلئة» عند بلوغ الحد، ومنع دخول العضو رقم 26 من التطبيق والخادم.
2. **قائمة الأعضاء المتواجدين داخل الغرفة:** عرض مباشر لجميع الأعضاء وأدوارهم وحالة الكتم.
3. **المحادثات الخاصة (1 إلى 1):** صندوق وارد، قائمة أعضاء، ومحادثة خاصة مباشرة.
4. **الملف الشخصي والأصدقاء:** تعديل الاسم والحالة والنبذة، إدارة الأصدقاء، عرض الرصيد.
5. **المحفظة والهدايا الافتراضية:** رصيد عملات، مكافأة يومية، إرسال هدايا داخل الغرف بخصم/إضافة ذرّية من السيرفر، وسجل عمليات.
6. **لوحة الإشراف والصلاحيات:** أدوار (مالك / مشرف / عضو)، ترقية/إزالة مشرف (للمالك فقط)، كتم/فك كتم، طرد، حظر/فك حظر، وسجل تدقيق (`moderationLogs`).

## تشغيل خادم Node.js + Socket.IO

```bash
cd server
cp .env.example .env
npm install
npm test       # يشغّل اختبارات التكامل الشاملة (تشمل اختبار حد 25 شخص)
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
