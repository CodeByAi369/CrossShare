//
//  RealmDataManager.swift
//  CrossShare_iOS
//
//  Created by TS on 2025/11/4.
//

import Foundation
import RealmSwift

class RealmDataManager {
    static let shared = RealmDataManager()
    private var realm: Realm?
    
    private init() {
        setupRealm()
    }
    
    func setupRealm() {
        do {
            // Configure Realm
            let config = Realm.Configuration(
                schemaVersion: RealmSchemaVersion.currentVersion,
                migrationBlock: { migration, oldSchemaVersion in
                    // Handle future migrations here
                    if oldSchemaVersion < RealmSchemaVersion.currentVersion {
                        Logger.info("Migrating Realm from version \(oldSchemaVersion) to \(RealmSchemaVersion.currentVersion)")
                    }
                }
            )
            Realm.Configuration.defaultConfiguration = config
            
            // Initialize Realm instance
            realm = try Realm()
            Logger.info("Realm database path: \(realm?.configuration.fileURL?.absoluteString ?? "Unknown")")
        } catch {
            Logger.error("Failed to initialize Realm: \(error.localizedDescription)")
        }
    }
    
    // MARK: - Save
    
    /// Save DownloadItem to Realm database
    func saveDownloadItem(_ downloadItem: DownloadItem) {
        do {
            guard let realm = realm else {
                Logger.error("Realm is not initialized")
                return
            }
            
            try realm.write {
                // Check if a record with the same uuid already exists
                if let existingItem = realm.object(ofType: RealmDownloadItem.self, forPrimaryKey: downloadItem.uuid) {
                    // Update existing record
                    existingItem.ip = downloadItem.ip
                    existingItem.deviceName = downloadItem.deviceName
                    existingItem.fileId = downloadItem.fileId
                    existingItem.currentfileName = downloadItem.currentfileName
                    existingItem.currentFileSize = downloadItem.currentFileSize.map { Int64($0) }
                    existingItem.receiveSize = downloadItem.receiveSize.map { Int64($0) }
                    existingItem.totalSize = downloadItem.totalSize.map { Int64($0) }
                    existingItem.progress = downloadItem.progress
                    existingItem.finishTime = downloadItem.finishTime
                    existingItem.recvFileCnt = downloadItem.recvFileCnt.map { Int32($0) }
                    existingItem.totalFileCnt = downloadItem.totalFileCnt.map { Int32($0) }
                    existingItem.timestamp = downloadItem.timestamp
                    existingItem.isMutip = downloadItem.isMutip
                    existingItem.error = downloadItem.error
                    existingItem.updatedAt = Date()
                    Logger.info("Updated DownloadItem in Realm: \(downloadItem.uuid)")
                } else {
                    // Create new record
                    let realmItem = RealmDownloadItem(from: downloadItem)
                    realm.add(realmItem)
                    Logger.info("Saved new DownloadItem to Realm: \(downloadItem.uuid)")
                }
            }
        } catch {
            Logger.error("Failed to save DownloadItem to Realm: \(error.localizedDescription)")
        }
    }
    
    // MARK: - Load
    
    /// Load all DownloadItem records from Realm database
    func loadDownloadItems() -> [DownloadItem] {
        guard let realm = realm else {
            Logger.error("Realm is not initialized")
            return []
        }
        
        let realmItems = realm.objects(RealmDownloadItem.self)
            .sorted(byKeyPath: "timestamp", ascending: false)
        
        let items = Array(realmItems.map { $0.toDownloadItem() })
        Logger.info("Loaded \(items.count) DownloadItem(s) from Realm")
        return items
    }
    
    // MARK: - Delete
    
    /// Delete specific transfer record from database
    func deleteDownloadItem(with uuid: String) {
        do {
            guard let realm = realm else {
                Logger.error("Realm is not initialized")
                return
            }
            
            try realm.write {
                if let recordToDelete = realm.object(ofType: RealmDownloadItem.self, forPrimaryKey: uuid) {
                    realm.delete(recordToDelete)
                    Logger.info("DownloadItem deleted from Realm: \(uuid)")
                } else {
                    Logger.warning("DownloadItem not found in Realm: \(uuid)")
                }
            }
        } catch {
            Logger.error("Failed to delete DownloadItem from Realm: \(error.localizedDescription)")
        }
    }
    
    /// Delete all records from Realm database
    func deleteAllDownloadItems() {
        do {
            guard let realm = realm else {
                Logger.error("Realm is not initialized")
                return
            }
            
            try realm.write {
                let allItems = realm.objects(RealmDownloadItem.self)
                realm.delete(allItems)
                Logger.info("All DownloadItem records deleted from Realm")
            }
        } catch {
            Logger.error("Failed to delete all DownloadItem records from Realm: \(error.localizedDescription)")
        }
    }
    
    /// Delete items matching a filter condition
    func deleteDownloadItems(where predicate: (DownloadItem) -> Bool) {
        guard let realm = realm else {
            Logger.error("Realm is not initialized")
            return
        }
        
        // Convert Realm results to DownloadItem array and filter
        let realmItems = realm.objects(RealmDownloadItem.self)
        let allItems = Array(realmItems.map { $0.toDownloadItem() })
        let filteredItems = allItems.filter(predicate)
        
        guard !filteredItems.isEmpty else {
            Logger.info("No items to delete")
            return
        }
        
        // Get UUIDs of items to delete
        let uuidsToDelete = filteredItems.map { $0.uuid }
        
        do {
            try realm.write {
                // Find and delete Realm objects by UUID
                for uuid in uuidsToDelete {
                    if let itemToDelete = realm.object(ofType: RealmDownloadItem.self, forPrimaryKey: uuid) {
                        realm.delete(itemToDelete)
                    }
                }
                Logger.info("Deleted \(uuidsToDelete.count) DownloadItem(s) from Realm")
            }
        } catch {
            Logger.error("Failed to delete filtered DownloadItems from Realm: \(error.localizedDescription)")
        }
    }
}

