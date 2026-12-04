@echo off
set "JAVAC=C:\Program Files\Java\jdk-24\bin\javac.exe"
set "M2=C:\Users\user\.m2\repository"

set "MP=%M2%\org\openjfx\javafx-base\21.0.6\javafx-base-21.0.6-win.jar;%M2%\org\openjfx\javafx-graphics\21.0.6\javafx-graphics-21.0.6-win.jar;%M2%\org\openjfx\javafx-controls\21.0.6\javafx-controls-21.0.6-win.jar;%M2%\org\openjfx\javafx-fxml\21.0.6\javafx-fxml-21.0.6-win.jar;%M2%\org\mongodb\mongodb-driver-sync\5.6.5\mongodb-driver-sync-5.6.5.jar;%M2%\org\mongodb\bson\5.6.5\bson-5.6.5.jar;%M2%\org\mongodb\mongodb-driver-core\5.6.5\mongodb-driver-core-5.6.5.jar;%M2%\org\mongodb\bson-record-codec\5.6.5\bson-record-codec-5.6.5.jar"

if not exist target\classes mkdir target\classes

"%JAVAC%" -d target\classes --module-path "%MP%" src\main\java\module-info.java src\main\java\com\dess\dashboard\DatabaseManager.java src\main\java\com\dess\dashboard\DESSDashboardFX.java

echo Compilation finished with code %ERRORLEVEL%
