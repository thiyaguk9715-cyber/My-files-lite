# My Files Lite

Independent Android file-manager sample, **not a copy of Fylo's source code, brand, or assets**.

## Features
- Android Storage Access Framework folder picker (no all-files access permission)
- Browse selected folders and subfolders, search/filter items within current folder
- Open, share, rename, delete (with confirmation), create folders
- Copy and move individual files where the storage provider supports these operations
- Dark UI, no internet permission and no tracking

## Not included
Full-storage scanning, ZIP extraction, folder copy/move, multi-select, recycle bin, cloud drives, and other advanced Fylo features. Android 11+ restrictions prevent choosing some system locations. Do not test delete/move on important files until verified on device.

## APK
GitHub Actions runs on pushes to **main**. Open **Actions > Build My Files Lite APK**, open a **successful** run, download **MyFilesLite-debug-apk**, unzip and install **app-debug.apk** on Android. The app requires Android 8.0+.

Source is experimental. Device testing is not yet complete.
