//
//  FileTransferDataManager.swift
//  CrossShare_iOS
//
//  Created by ts on 2025/7/16.
//

import UIKit

protocol FileTransferDataObserver: AnyObject {
    func dataDidUpdate(_ data: [DownloadItem])
}

private class WeakObserver {
    weak var observer: FileTransferDataObserver?
    
    init(observer: FileTransferDataObserver) {
        self.observer = observer
    }
}

class FileTransferDataManager {
    static let shared = FileTransferDataManager()
    
    private var dataArray: [DownloadItem] = []
    private var observers: [WeakObserver] = []
    
    public var isNewDataTransfering: Bool  = false
    private init() {
        loadHistoricalData()
        addNotifications()
    }
    
    /// Load historical data from Realm database
    private func loadHistoricalData() {
        dataArray = RealmDataManager.shared.loadDownloadItems()
        Logger.info("FileTransferDataManager: Loaded \(dataArray.count) historical items from Realm")
    }
    
    private func addNotifications() {
        NotificationCenter.default.addObserver(
            self,
            selector: #selector(receiveNewFiles(_:)),
            name: ReceiveFuleSuccessNotification,
            object: nil
        )
    }
    
    @objc private func receiveNewFiles(_ ntf: Notification) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }

            if let userInfo = ntf.userInfo as? [String: Any],
               let newItem = userInfo["download"] as? DownloadItem {
                
                self.updateDataArray(with: newItem)
                self.notifyObservers()
            }
        }
    }
    
    private func updateDataArray(with newItem: DownloadItem) {
        if let index = dataArray.firstIndex(where: { $0.uuid == newItem.uuid }) {
            let existing = dataArray[index]
            let existingCompleted = (existing.receiveSize ?? 0) >= (existing.totalSize ?? 0) && existing.error == nil
            let incomingIsNewAttemptOrFailure = (newItem.receiveSize ?? 0) < (newItem.totalSize ?? 0) || newItem.error != nil

            // If an already-completed record is receiving a new attempt (or a failure), keep the old
            // record and create a new entry to avoid overwriting the successful history.
            if existingCompleted && incomingIsNewAttemptOrFailure {
                isNewDataTransfering = true
                let duplicated = cloneItem(newItem, overrideUUID: UUID().uuidString)
                dataArray.append(duplicated)
                RealmDataManager.shared.saveDownloadItem(duplicated)
            } else {
                isNewDataTransfering = false
                dataArray[index].receiveSize = newItem.receiveSize
                dataArray[index].totalSize = newItem.totalSize
                dataArray[index].finishTime = newItem.finishTime
                dataArray[index].timestamp = newItem.timestamp
                dataArray[index].progress = newItem.progress
                // Update error status if present (always update, even if nil, to clear previous errors)
                dataArray[index].error = newItem.error
                if let recvFileCnt = newItem.recvFileCnt, let currentfileName = newItem.currentfileName {
                    dataArray[index].recvFileCnt = recvFileCnt
                    dataArray[index].currentfileName = currentfileName
                }
                // Save updated item to Realm
                RealmDataManager.shared.saveDownloadItem(dataArray[index])
            }
        } else {
            Logger.info("[FileTransferDataManager] No matching item found, adding as new item")
            isNewDataTransfering = true
            dataArray.append(newItem)
            let fileCnt = (newItem.totalFileCnt ?? 0)
            let fileMsg = fileCnt > 1 ? "\(fileCnt) files" : "\(fileCnt) file"
            let deviceName = newItem.deviceName ?? ""
            let params: [String] = [fileMsg, deviceName]
            PushNotiManager.shared.sendLocalNotification(code: .receiveStart, with: params)
            // Save new item to Realm
            RealmDataManager.shared.saveDownloadItem(newItem)
        }
        dataArray.sort { ($0.timestamp ?? 0) > ($1.timestamp ?? 0) }
    }
    
    func addObserver(_ observer: FileTransferDataObserver) {
        observers.append(WeakObserver(observer: observer))
        cleanupObservers()
    }
    
    func removeObserver(_ observer: FileTransferDataObserver) {
        observers.removeAll { $0.observer === observer }
    }
    
    private func notifyObservers() {
        cleanupObservers()
        observers.forEach { $0.observer?.dataDidUpdate(dataArray) }
    }
    
    private func cleanupObservers() {
        observers.removeAll { $0.observer == nil }
    }
    
    func getCurrentData() -> [DownloadItem] {
        return dataArray
    }
    
    func removeItem(withUUID uuid: String) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            if let index = self.dataArray.firstIndex(where: { $0.uuid == uuid }) {
                self.dataArray.remove(at: index)
                self.notifyObservers()
                Logger.info("FileTransferDataManager: Removed item with UUID: \(uuid)")
            }
        }
    }
    
    // Create a copy of DownloadItem, optionally overriding UUID
    private func cloneItem(_ item: DownloadItem, overrideUUID: String? = nil) -> DownloadItem {
        let copy = DownloadItem()
        copy.uuid = overrideUUID ?? item.uuid
        copy.fileId = item.fileId
        copy.ip = item.ip
        copy.deviceName = item.deviceName
        copy.currentfileName = item.currentfileName
        copy.receiveSize = item.receiveSize
        copy.totalSize = item.totalSize
        copy.progress = item.progress
        copy.finishTime = item.finishTime
        copy.recvFileCnt = item.recvFileCnt
        copy.totalFileCnt = item.totalFileCnt
        copy.timestamp = item.timestamp
        copy.isMutip = item.isMutip
        copy.error = item.error
        copy.currentFileSize = item.currentFileSize
        return copy
    }
}
