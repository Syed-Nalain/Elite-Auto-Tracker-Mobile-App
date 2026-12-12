# Run Manager against local Traccar

The local toolchain lives under `D:\CodexTools`: Flutter 3.47.7, Dart,
Temurin JDK 17, Android command-line tools, SDK platforms, NDK, and emulator.
The Android virtual device is named `TraccarLocal` and uses Android 14.

Keep the Traccar server running at `http://localhost:8082`. From PowerShell:

```powershell
& 'C:\Users\PIXLAPS\Tracker\traccar-manager\run-local.ps1'
```

The script starts the emulator if needed, forwards its port 8082 to this PC,
and launches Flutter with `TRACCAR_SERVER_URL=http://localhost:8082`.
Press `r` in the Flutter terminal for hot reload, or `R` for hot restart.
Use a local Traccar account to sign in.

For manual Flutter commands, load the environment first:

```powershell
. 'C:\Users\PIXLAPS\Tracker\traccar-manager\local-env.ps1'
Set-Location 'C:\Users\PIXLAPS\Tracker\traccar-manager'
flutter analyze
```

ADB uses port **15037**, because the local Traccar Docker port range includes
ADB's default port 5037. The app still connects to port **8082** through
`adb reverse`; this custom ADB port does not change the server address.

`TRACCAR_SERVER_URL` changes only the default server. A server explicitly saved
using the app's server selector takes precedence. Builds without this define
retain the upstream demo-server default.

The Gradle plugin is updated to 9.1.1 and the compile SDK target is explicitly
`android-37.0` to match the installed Android SDK naming.
Kotlin incremental compilation is disabled to avoid its cross-drive cache error
when the project is on C: and the dependency cache is on D:. Flutter hot reload
remains available.
