@echo off
set "JAVA=C:\Program Files\Java\jdk-24\bin\javaw.exe"
set "M2=C:\Users\user\.m2\repository"

"%JAVA%" --module-path "%M2%\org\openjfx\javafx-base\21.0.6\javafx-base-21.0.6-win.jar;%M2%\org\openjfx\javafx-graphics\21.0.6\javafx-graphics-21.0.6-win.jar;%M2%\org\openjfx\javafx-controls\21.0.6\javafx-controls-21.0.6-win.jar;%M2%\org\openjfx\javafx-fxml\21.0.6\javafx-fxml-21.0.6-win.jar;%M2%\org\mongodb\mongodb-driver-sync\5.6.5\mongodb-driver-sync-5.6.5.jar;%M2%\org\mongodb\bson\5.6.5\bson-5.6.5.jar;%M2%\org\mongodb\mongodb-driver-core\5.6.5\mongodb-driver-core-5.6.5.jar;%M2%\org\mongodb\bson-record-codec\5.6.5\bson-record-codec-5.6.5.jar;target\classes" --add-modules javafx.controls,javafx.fxml,org.mongodb.driver.sync.client,org.mongodb.bson,org.mongodb.driver.core -m com.bank.dessdashboardfx/com.dess.dashboard.DESSDashboardFX
