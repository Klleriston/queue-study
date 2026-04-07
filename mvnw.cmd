@ECHO OFF
SETLOCAL

set BASE_DIR=%~dp0
set WRAPPER_DIR=%BASE_DIR%.mvn\wrapper
set MAVEN_VERSION=3.9.9
set MAVEN_BASE_URL=https://repo.maven.apache.org/maven2
if not "%MVNW_REPOURL%"=="" set MAVEN_BASE_URL=%MVNW_REPOURL%
set MAVEN_DIST_URL=%MAVEN_BASE_URL%/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip
set MAVEN_HOME_DIR=%WRAPPER_DIR%\apache-maven-%MAVEN_VERSION%

if not exist "%MAVEN_HOME_DIR%\bin\mvn.cmd" (
  if not exist "%WRAPPER_DIR%" mkdir "%WRAPPER_DIR%"
  set ARCHIVE=%WRAPPER_DIR%\apache-maven-%MAVEN_VERSION%-bin.zip
  if not exist "%ARCHIVE%" (
    powershell -Command "Invoke-WebRequest -Uri '%MAVEN_DIST_URL%' -OutFile '%ARCHIVE%'"
  )
  powershell -Command "Expand-Archive -Path '%ARCHIVE%' -DestinationPath '%WRAPPER_DIR%' -Force"
)

"%MAVEN_HOME_DIR%\bin\mvn.cmd" %*
