<div align="center">

<img src="docs/banner.png" alt="Моя Школа M3 — баннер" width="100%" />

<br />
<br />

[![Release](https://img.shields.io/github/v/release/mikkikss/MySchool?style=for-the-badge&color=4E74F9&label=APK)](https://github.com/mikkikss/MySchool/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-34C759?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android](https://img.shields.io/badge/Android-8.0%2B-1C1D20?style=for-the-badge&logo=android&logoColor=3DDC84)](https://github.com/mikkikss/MySchool/releases)
[![Regions](https://img.shields.io/badge/Регионы-12_субъектов_РФ-F59E0B?style=for-the-badge)](#поддерживаемые-регионы)
[![License](https://img.shields.io/badge/License-MIT-94A3B8?style=for-the-badge)](LICENSE)

<br />

**Быстрый, лёгкий (1.7 МБ) и минималистичный Android-клиент для электронного дневника «Моя школа» и МЭШ.**  
Написан с нуля на **Kotlin 2.0 + Coroutines + StateFlow + Jetpack Compose (Material 3)**.

[Скачать APK](https://github.com/mikkikss/MySchool/releases/latest) · [Возможности](#главные-фишки) · [12 регионов](#поддерживаемые-регионы) · [Сборка](#сборка-из-исходников)

</div>

---

## Интерфейс

<div align="center">
  <img src="docs/screenshots.png" alt="Экраны приложения Моя Школа M3" width="100%" />
</div>

<br />

<div align="center">
  <img src="docs/features.png" alt="Топы класса и прогноз итоговых" width="100%" />
</div>

---

## Главные фишки

- **Ультралёгкий и быстрый** — релизный APK весит всего **~1.7 МБ**, без тяжёлых библиотек, рекламы и телеметрии.
- **Мгновенный запуск из офлайн-кэша** — расписание, оценки, домашка и топы открываются сразу из локального снимка и тихо обновляются в фоне.
- **Встроенный вход через Госуслуги (ЕСИА) и по паролю** — авторизация проходит прямо в защищённом WebView внутри приложения, поэтому официальный клиент не перехватывает вход. Также доступен вход по токену и полноценный офлайн **Демо-режим**.
- **Умный калькулятор четверти и цели** — расчёт средневзвешенного балла по каждому предмету и за всю четверть сразу, выбор порога округления (`x.50` / `x.55` / `x.60` / `x.65`), веса (`×1..×5`) и понятный прогноз на русском: сколько нужно до пятёрки или какой запас четвёрок.
- **Домашние задания с тестами и материалами МЭШ** — интерактивные чекбоксы с синхронизацией на сервер, оранжевый значок срочности только для «сегодня» и «завтра», кнопка «Поделиться» и запуск прикреплённых тестов/материалов прямо внутри приложения.
- **Вкладка «Школа» со всеми топами** — крупные панели рейтинга по каждой четверти и за год + список топов по каждому предмету. Любого одноклассника можно подписать в одно касание — имя сохранится для всех рейтингов.
- **Material 3 + AMOLED + Material You** — тёмная, светлая, системная и абсолютно чёрная AMOLED-темы, плавные 60 FPS переходы и настраиваемые фоновые уведомления о новых оценках (включая режим «только по Wi-Fi»).

---

## Поддерживаемые регионы

| Код | Регион | Портал |
|:---:|---|---|
| **16** | Республика Татарстан | `ms-edu.tatar.ru` |
| **77** | Москва (МЭШ) | `school.mos.ru` |
| **50** | Московская область | `authedu.mosreg.ru` |
| **40** | Калужская область | `education.admoblkaluga.ru` |
| **72** | Тюменская область | `myschool.72to.ru` |
| **05** | Республика Дагестан | `myschool.05edu.ru` |
| **89** | Ямало-Ненецкий АО (ЯНАО) | `school.yanao.ru` |
| **02** | Республика Башкортостан | `dnevnik.edurb.ru` |
| **10** | Республика Карелия | `karelia.minedu.ru` |
| **35** | Вологодская область | `dnevnik.edu35.ru` |
| **69** | Тверская область | `dnevnik.tvobr.ru` |
| **51** | Мурманская область | `edu.mso51.ru` |

---

## Установка

1. Перейдите в [**Releases**](https://github.com/mikkikss/MySchool/releases/latest) и скачайте `MySchool-1.0.0-release.apk`.
2. Установите APK на Android 8.0+ и выберите свой регион из списка.
3. Войдите через Госуслуги (или попробуйте **Демо-режим** без входа).

---

## Сборка из исходников

Требования: **JDK 17 / 21**, Android SDK (`compileSdk 36`, `minSdk 26`).

```bash
git clone https://github.com/mikkikss/MySchool.git
cd MySchool

# Запуск юнит-тестов
./gradlew testDebugUnitTest

# Релизная сборка APK (R8)
./gradlew assembleRelease
```

Готовый APK появится в `app/build/outputs/apk/release/`.

---

## Авторы и лицензия

Создано совместно **mikkikss** × **Antigravity AI**.  
Проект распространяется под лицензией [MIT](LICENSE).
