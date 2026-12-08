# PeNotes

Android-приложение для заметок на Kotlin, Jetpack Compose и Material 3.

## Этап 1

Базовая структура проекта и пустой экран с текстом
«Добро пожаловать в PeNotes». Автоматическая сборка APK настроена
через GitHub Actions.

## Этап 2

Локальный слой данных на Room: сущности `Note` и `Folder`,
`NoteDao` и `AppDatabase`.

## Этап 3

Главный экран: нижняя навигация на три вкладки, поиск и список
заметок из Room в виде карточек. Вкладки «Избранное» и «Папки»
пока показывают пустые состояния — их функциональность будет
на следующих этапах.

## Этап 4

Базовый редактор: создание заметки через FAB, открытие существующей
заметки по ID, сохранение, удаление и переключатель «В избранное».

## Этап 5

Автосохранение в редакторе через debounce и при выходе с экрана,
ручная кнопка сохранения убрана. Вкладка «Избранное» показывает
только заметки с `isFavorite = true`, переключатель в редакторе
сразу сохраняет статус в Room.

## Сборка

Локальная сборка требует JDK 17 и Android SDK (compileSdk 35):

```bash
./gradlew assembleDebug
```

APK появится в `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions

Workflow `.github/workflows/build.yml` запускается при push в `main`,
при pull request и вручную через `workflow_dispatch`.

- Каждая сборка загружает `app-debug.apk` в Actions Artifacts.
- При push тега вида `v1.0.0` APK дополнительно публикуется
  в GitHub Releases.

```bash
git tag v1.0.0
git push origin v1.0.0
```
