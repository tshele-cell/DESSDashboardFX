param()

$java = "C:\Program Files\Java\jdk-24\bin\javaw.exe"
$m2 = "C:\Users\user\.m2\repository"

$jars = @(
    "$m2\org\openjfx\javafx-base\21.0.6\javafx-base-21.0.6-win.jar",
    "$m2\org\openjfx\javafx-graphics\21.0.6\javafx-graphics-21.0.6-win.jar",
    "$m2\org\openjfx\javafx-controls\21.0.6\javafx-controls-21.0.6-win.jar",
    "$m2\org\openjfx\javafx-fxml\21.0.6\javafx-fxml-21.0.6-win.jar",
    "$m2\org\mongodb\mongodb-driver-sync\5.6.5\mongodb-driver-sync-5.6.5.jar",
    "$m2\org\mongodb\bson\5.6.5\bson-5.6.5.jar",
    "$m2\org\mongodb\mongodb-driver-core\5.6.5\mongodb-driver-core-5.6.5.jar",
    "$m2\org\mongodb\bson-record-codec\5.6.5\bson-record-codec-5.6.5.jar",
    "target\classes"
)

$modulePath = $jars -join ";"

$process = Start-Process -FilePath $java -ArgumentList @(
    "--module-path", $modulePath,
    "--add-modules", "javafx.controls,javafx.fxml,org.mongodb.driver.sync.client,org.mongodb.bson,org.mongodb.driver.core",
    "-m", "com.bank.dessdashboardfx/com.dess.dashboard.DESSDashboardFX"
) -WorkingDirectory $PSScriptRoot -PassThru

Write-Host "Started process ID: $($process.Id)"

