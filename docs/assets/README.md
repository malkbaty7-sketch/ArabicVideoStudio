# أصول الأيقونة

- `play-store-icon-512.png.b64`: أيقونة متجر Play بحجم 512×512 مشفّرة Base64 لأن موصّل GitHub المستخدم في الدفع يقبل الملفات النصية UTF-8 فقط ويرفض PNG الثنائي. لفكّها: `base64 -d play-store-icon-512.png.b64 > play-store-icon-512.png`
- مصدر أيقونة التطبيق المختارة موجود في `app/icon/app-icon-source.jpg.b64`، ومهمة Gradle `generateLauncherIcons` تفكّه أثناء البناء وتنتج أيقونات Adaptive وLegacy وRound بكل الكثافات داخل APK.
