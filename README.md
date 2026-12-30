# ZIP2REPO

Native Android Kotlin app that creates a GitHub repository and uploads the contents of a selected ZIP file.

## Features in this starter
- Android Storage Access Framework ZIP picker
- Public/private repository selection
- GitHub Personal Access Token authentication
- Encrypted token storage using AndroidX Security Crypto
- ZIP path traversal checks
- GitHub Git Data API: blobs → tree → commit → update `main`
- Upload status and repository link

## Build
Requirements: Android Studio, JDK 17, Android SDK 35, Gradle 8.9.

1. Open this folder in Android Studio.
2. Allow Gradle sync and dependency downloads.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).

## GitHub token
For this starter, create a **classic Personal Access Token** with the `repo` scope (required to create public/private repositories and push contents). Keep the token private and never commit it to GitHub. Fine-grained-token support can be added with a separate repository-creation flow and permission checks.

## Current MVP limitations
- Upload is synchronous and intended for small/medium ZIP projects.
- Maximum 500 files; each file is limited to 90 MiB in this starter.
- GitHub API request/rate limits apply; this is not a Git LFS uploader.
- Repository creation happens before file upload. If upload fails, the new repository may remain empty/partially initialized.
- Only the `main` branch is updated.
- Add robust retry, cancellation, duplicate-name handling, progress percentages, and background WorkManager upload before production release.

## Project structure
```text
ZIP2REPO/
├── app/
│   ├── src/main/AndroidManifest.xml
│   └── src/main/java/com/zip2repo/
│       ├── MainActivity.kt
│       ├── GitHubUploader.kt
│       ├── ZipReader.kt
│       └── TokenStore.kt
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```


## Build APK automatically with GitHub Actions

The workflow at `.github/workflows/android-build.yml` runs on pushes to `main`/`master`, pull requests, and manual dispatch.

1. Push this project to a GitHub repository.
2. Open the repository's **Actions** tab.
3. Select **ZIP2REPO Android APK Build** and choose **Run workflow** for a manual build (or push a commit).
4. Open the completed workflow run and download the `ZIP2REPO-debug-apk` artifact.

This produces a debug APK for testing, not a signed Play Store release. The workflow builds with JDK 17 and Gradle 8.9; Android Gradle Plugin downloads the required Android build components.
