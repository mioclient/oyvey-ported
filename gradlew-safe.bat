@echo off
setlocal
set "WRAPPER=%~dp0gradle\trusted-wrapper\gradle\wrapper\gradle-wrapper.jar"
set "EXPECTED=423CB469CCC0ECC31F0E4E1C309976198CCB734CDCBB7029D4BDA0F18F57E8D9"
powershell -NoProfile -Command "if ((Get-FileHash -LiteralPath '%WRAPPER%' -Algorithm SHA256).Hash -ne '%EXPECTED%') { exit 1 }" || (
    echo Trusted Gradle wrapper is missing or has an invalid checksum.
    exit /b 1
)
if defined JAVA_HOME (
    set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
) else (
    set "JAVA_EXE=java.exe"
)
"%JAVA_EXE%" "-Dorg.gradle.appname=gradlew-safe" -classpath "%WRAPPER%" org.gradle.wrapper.GradleWrapperMain -p "%~dp0." %*
exit /b %ERRORLEVEL%
