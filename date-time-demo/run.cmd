@echo off
rem Java date-time demo launcher for Windows cmd.
rem   run.cmd           run all chapters
rem   run.cmd 7         run chapter 7 only
rem   run.cmd list      list all chapters

setlocal
chcp 65001 >nul
pushd "%~dp0"

if not exist "target\classes" mkdir "target\classes"

dir /s /b "src\main\java\*.java" > "%TEMP%\date-time-demo-files.txt"
javac -encoding UTF-8 -d "target\classes" @"%TEMP%\date-time-demo-files.txt"
if errorlevel 1 goto :buildfail

java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "target\classes" com.learn.datetime.Main %*
set RC=%ERRORLEVEL%
popd
exit /b %RC%

:buildfail
echo.
echo Build failed. Please install JDK 17+ and make sure java/javac are on PATH.
popd
exit /b 1