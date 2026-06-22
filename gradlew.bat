@rem Gradle startup script for Windows. Requires gradle\wrapper\gradle-wrapper.jar.
@rem If missing, run: gradle wrapper --gradle-version 8.10.2
@echo off
set DIRNAME=%~dp0
set CLASSPATH=%DIRNAME%gradle\wrapper\gradle-wrapper.jar
if not exist "%CLASSPATH%" (
  echo gradle-wrapper.jar not found. Generate it with: gradle wrapper --gradle-version 8.10.2
  exit /b 1
)
java -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
