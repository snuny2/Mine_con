@echo off
chcp 65001 >nul
setlocal

rem 서버를 옮기면 아래 경로만 바꾸세요
set "PLUGINS=C:\Users\efzxc\Desktop\minecraft\server\1.21.11 paper\plugins"
set "PROJECT=%~dp0mc-plugin"
rem 편집기가 target에 만든 깨진 클래스가 섞이지 않게 별도 폴더에서 빌드
set "OUT=%TEMP%\reverse1999-deploy"
set "JAR=%OUT%\customskill-1.0.0.jar"

if not exist "%PLUGINS%\" (
    echo [실패] 서버 plugins 폴더가 없습니다: "%PLUGINS%"
    goto fail
)

echo [1/2] 빌드 중...
call mvn -q -f "%PROJECT%\pom.xml" "-Dbuild.dir=%OUT%" clean package
if errorlevel 1 (
    echo [실패] 빌드 오류. 서버에는 복사하지 않았습니다.
    goto fail
)

echo [2/2] 서버로 복사 중...
copy /Y "%JAR%" "%PLUGINS%\" >nul
if errorlevel 1 (
    echo [실패] 복사하지 못했습니다.
    goto fail
)

echo.
echo [완료] 게임에서 아래 명령어를 입력하세요:
echo     /bukkit:reload confirm
echo.
pause
exit /b 0

:fail
echo.
pause
exit /b 1
