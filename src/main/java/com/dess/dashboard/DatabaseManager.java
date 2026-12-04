package com.dess.dashboard;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;

import org.bson.Document;
import java.util.ArrayList;
import java.util.List;

public class DatabaseManager {
    private static final String URI = "mongodb://localhost:27017"; // Local default connection
    private static final String DB_NAME = "DESS_Dashboard";
    private static final String COLLECTION_NAME = "balance_sheet";
    private MongoCollection<Document> collection;

    public DatabaseManager() {
        // Establish connection
        MongoClient mongoClient = MongoClients.create(URI);
        MongoDatabase database = mongoClient.getDatabase(DB_NAME);
        collection = database.getCollection(COLLECTION_NAME);
    }

    // 1. Insert record
    public void insertRecord(String category, String name, double amount) {
        Document doc = new Document("category", category)
                .append("name", name)
                .append("amount", amount);
        collection.insertOne(doc);
    }

    // 2. Read all records
    public List<Document> getAllRecords() {
        return collection.find().into(new ArrayList<>());
    }

    // 3. Delete record (delete by name and category, or use _id)
    public void deleteRecord(String name) {
        collection.deleteOne(new Document("name", name));
    }

    // 4. Update record (simplified version: update amount by name)
    public void updateRecordAmount(String name, double newAmount) {
        collection.updateOne(
                new Document("name", name),
                new Document("$set", new Document("amount", newAmount))
        );
    }
}