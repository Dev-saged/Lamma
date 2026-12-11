# لَمَّة · LAMMA

تطبيق أندرويد لتسجيل وحساب نتائج جلسات **تركس** و**طرنيب** على الطاولة — بدل الورقة والقلم.
An Android app for scoring real-world Trix and Tarneeb card sessions. Arabic-first, fully offline.

## المزايا

- **تركس**: عادية، كمبلكس، شراكة، كمبلكس شراكة — العقود الخمسة، الممالك الأربع، التدبيل.
- **طرنيب**: كلاسيكي، سوري 41، مصري (دبل وري دبل وصن)، 400، ونظام قواعد مخصص.
- تسجيل سريع بأقل ضغطات، تحقق حسابي من كل جولة، تراجع وإعادة وتصحيح مع سجل تدقيق كامل.
- إحصائيات اللاعبين والفرق والمواجهات، وضع ليلي ونهاري، عربي (افتراضي) وإنجليزي مع RTL.
- تعليقات صوتية فلسطينية تعمل دون إنترنت مع حزم قابلة للتوسعة.
- Offline first: قاعدة Room محلية، حفظ فوري، نسخ احتياطي واستعادة ونقل بين الأجهزة.

## البناء

```bash
./gradlew :app:testReleaseUnitTest   # unit tests (scoring engines, validation, undo)
./gradlew :app:assembleRelease       # release APK
```

التوقيع: ضع ملف الـkeystore خارج المستودع ومرّر `LAMMA_KEYSTORE_FILE` و`LAMMA_KEYSTORE_PASSWORD`
و`LAMMA_KEY_ALIAS` و`LAMMA_KEY_PASSWORD` كخصائص Gradle أو متغيرات بيئة. CI يبني الإصدار الموقّع
من أسرار GitHub (انظر `.github/workflows/android.yml`).

## البنية

- `domain/trix` — محرك تركس (عقود، تدبيل، ممالك، شراكة).
- `domain/tarneeb` — محرك طرنيب موحّد بقواعد قابلة للتخصيص لكل نظام.
- `domain/validation` — تحقق رياضي: مجاميع، حدود، حالات مستحيلة، إرشاد إصلاح.
- `domain/session` — سجل أحداث مع تراجع/إعادة/تصحيح مدقَّق.
- `data` — Room + DataStore + نسخ احتياطي JSON.
- `ui` — Jetpack Compose، عربي أولًا، بدون أي إيموجي في الواجهة.

الاختبارات في `app/src/test` تغطي كل قواعد الحساب: العقود، التدبيل، الكبوت، السالب، النهايات،
والحالات الاستثنائية.
