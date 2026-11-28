@echo off
setlocal
set APP_HOME=%~dp0
set JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar

if not exist "%JAR%" (
    echo Missing gradle-wrapper.jar. Run: gradle wrapper --gradle-version 8.9
    echo Or open this folder with Android Studio and let Gradle Sync generate it.
    exit /b 1
)

java -classpath "%JAR%" org.gradle.wrapper.GradleWrapperMain %*
endlocal
