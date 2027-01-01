@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

set "NO_PAUSE=0"
if /i "%~1"=="--no-pause" set "NO_PAUSE=1"

REM --- 1. Ensure JAVA_HOME is available ---
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" (
        set "PATH=%JAVA_HOME%\bin;%PATH%"
        goto :java_ready
    )
)
where java >nul 2>&1
if not errorlevel 1 goto :java_ready

for %%D in (
    "%USERPROFILE%\scoop\apps\temurin21-jdk\current"
    "%USERPROFILE%\scoop\apps\openjdk21\current"
    "%LOCALAPPDATA%\Programs\Android Studio\jbr"
    "C:\Program Files\Android\Android Studio\jbr"
) do (
    if exist "%%~D\bin\java.exe" (
        set "JAVA_HOME=%%~D"
        set "PATH=%%~D\bin;%PATH%"
        echo [INFO] 检测到 JDK: %%~D
        goto :java_ready
    )
)
echo [WARN] 未检测到 JAVA_HOME，将尝试使用 Gradle 默认环境...

:java_ready
REM --- 2. Auto-detect Windows system proxy (plain host:port) ---
set "PROXY_ENABLE="
set "PROXY_SERVER="
set "PROXY_ARGS="

for /f "tokens=3" %%A in ('reg query "HKCU\Software\Microsoft\Windows\CurrentVersion\Internet Settings" /v ProxyEnable 2^>nul ^| findstr /i "ProxyEnable"') do (
    set "PROXY_ENABLE=%%A"
)
if /i "%PROXY_ENABLE%"=="0x1" (
    for /f "tokens=2*" %%A in ('reg query "HKCU\Software\Microsoft\Windows\CurrentVersion\Internet Settings" /v ProxyServer 2^>nul ^| findstr /i "ProxyServer"') do (
        set "PROXY_SERVER=%%B"
    )
)

if defined PROXY_SERVER (
    echo %PROXY_SERVER%| findstr /r "^[^=; ]*:[0-9][0-9]*$" >nul
    if not errorlevel 1 (
        for /f "tokens=1,2 delims=:" %%H in ("%PROXY_SERVER%") do (
            set "PROXY_HOST=%%H"
            set "PROXY_PORT=%%I"
        )
    )
)

if defined PROXY_HOST if defined PROXY_PORT (
    set "PROXY_ARGS=-Dhttp.proxyHost=%PROXY_HOST% -Dhttp.proxyPort=%PROXY_PORT% -Dhttps.proxyHost=%PROXY_HOST% -Dhttps.proxyPort=%PROXY_PORT%"
    set "GRADLE_OPTS=-Dhttp.proxyHost=%PROXY_HOST% -Dhttp.proxyPort=%PROXY_PORT% -Dhttps.proxyHost=%PROXY_HOST% -Dhttps.proxyPort=%PROXY_PORT% %GRADLE_OPTS%"
    set "HTTP_PROXY=http://%PROXY_HOST%:%PROXY_PORT%"
    set "HTTPS_PROXY=http://%PROXY_HOST%:%PROXY_PORT%"
    echo [INFO] 已启用系统代理: %PROXY_HOST%:%PROXY_PORT%
)

REM --- 3. Build Debug APK ---
echo.
echo [1/2] 正在编译 Debug APK ...
call "%~dp0gradlew.bat" %PROXY_ARGS% assembleDebug
if errorlevel 1 goto :fail

REM --- 4. Copy and overwrite root Pianoid.apk ---
set "SRC_APK=%~dp0app\build\outputs\apk\debug\app-debug.apk"
set "DST_APK=%~dp0Pianoid.apk"

if not exist "%SRC_APK%" (
    echo [ERROR] 未找到编译产物: %SRC_APK%
    goto :fail
)

echo.
echo [2/2] 正在覆盖根目录 Pianoid.apk ...
copy /Y "%SRC_APK%" "%DST_APK%" >nul
if errorlevel 1 (
    echo [ERROR] 复制 APK 失败，请检查文件是否被占用。
    goto :fail
)

echo.
for %%F in ("%DST_APK%") do (
    echo [完成] 已更新 APK: %%~fF
    echo        大小: %%~zF 字节   时间: %%~tF
)
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 0

:fail
echo.
echo [失败] 编译或复制未完成，请查看上方错误信息。
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 1
