module com.bank.dessdashboardfx {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.mongodb.driver.sync.client;
    requires org.mongodb.bson;
    requires org.mongodb.driver.core;

    exports com.dess.dashboard to javafx.graphics;
}