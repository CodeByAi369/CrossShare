//
//  RealmModels.swift
//  CrossShare_iOS
//
//  Created by TS on 2025/11/4.
//

import Foundation
import RealmSwift

/// Realm 版本号
enum RealmSchemaVersion {
    static let currentVersion: UInt64 = 1
}

/// 文件传输信息模型（Realm版本）
class RealmDownloadItem: Object {
    @Persisted(primaryKey: true) var uuid: String
    @Persisted var ip: String
    @Persisted var deviceName: String?
    @Persisted var fileId: String
    @Persisted var currentfileName: String?
    @Persisted var currentFileSize: Int64?
    @Persisted var receiveSize: Int64?
    @Persisted var totalSize: Int64?
    @Persisted var progress: Float?
    @Persisted var finishTime: Double?
    @Persisted var recvFileCnt: Int32?
    @Persisted var totalFileCnt: Int32?
    @Persisted var timestamp: Double?
    @Persisted var isMutip: Bool
    @Persisted var error: String?
    @Persisted var createdAt: Date = Date()
    @Persisted var updatedAt: Date = Date()
    
    /// 从 DownloadItem 创建 RealmDownloadItem
    convenience init(from downloadItem: DownloadItem) {
        self.init()
        self.uuid = downloadItem.uuid
        self.ip = downloadItem.ip
        self.deviceName = downloadItem.deviceName
        self.fileId = downloadItem.fileId
        self.currentfileName = downloadItem.currentfileName
        self.currentFileSize = downloadItem.currentFileSize.map { Int64($0) }
        self.receiveSize = downloadItem.receiveSize.map { Int64($0) }
        self.totalSize = downloadItem.totalSize.map { Int64($0) }
        self.progress = downloadItem.progress
        self.finishTime = downloadItem.finishTime
        self.recvFileCnt = downloadItem.recvFileCnt.map { Int32($0) }
        self.totalFileCnt = downloadItem.totalFileCnt.map { Int32($0) }
        self.timestamp = downloadItem.timestamp
        self.isMutip = downloadItem.isMutip
        self.error = downloadItem.error
    }
    
    /// 转换回 DownloadItem
    func toDownloadItem() -> DownloadItem {
        let item = DownloadItem()
        item.uuid = self.uuid
        item.ip = self.ip
        item.deviceName = self.deviceName
        item.fileId = self.fileId
        item.currentfileName = self.currentfileName
        item.currentFileSize = self.currentFileSize.map { UInt64($0) }
        item.receiveSize = self.receiveSize.map { UInt64($0) }
        item.totalSize = self.totalSize.map { UInt64($0) }
        item.progress = self.progress
        item.finishTime = self.finishTime
        item.recvFileCnt = self.recvFileCnt.map { UInt32($0) }
        item.totalFileCnt = self.totalFileCnt.map { UInt32($0) }
        item.timestamp = self.timestamp
        item.isMutip = self.isMutip
        item.error = self.error
        return item
    }
}

