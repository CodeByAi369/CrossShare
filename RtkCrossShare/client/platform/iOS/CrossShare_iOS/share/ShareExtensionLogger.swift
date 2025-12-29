//
//  ShareExtensionLogger.swift
//  share
//
//  Created by ts on 2025/1/20.
//

import Foundation
import MMWormhole

/// Logger dedicated for Share Extension
/// Records logs and simultaneously sends them to the main app via MMWormhole
class ShareExtensionLogger {
    
    static let shared = ShareExtensionLogger()
    
    private let wormhole: MMWormhole
    private let logIdentifier = "crossShareExtension.log"
    private let appGroupId: String
    private let directoryName = "crossShareExtension"
    
    private init() {
        // Get App Group ID from UserDefaults
        appGroupId = UserDefaults.groupId
        
        // Initialize MMWormhole with App Group ID and directory name
        wormhole = MMWormhole(applicationGroupIdentifier: appGroupId, optionalDirectory: directoryName)
    }
    
    /// Log message and send to main app
    func log(_ message: String, type: Logger.LogType = .info, file: String = #file, function: String = #function, line: Int = #line) {
        // First call the original Logger to record logs (in Share Extension)
        Logger.shared.log(message, type: type, file: file, function: function, line: line)
        
        // Prepare log data to send to main app
        let fileName = URL(fileURLWithPath: file).lastPathComponent
        let logData: [String: Any] = [
            "message": message,
            "type": type.rawValue,
            "file": fileName,
            "function": function,
            "line": line,
            "timestamp": Date().timeIntervalSince1970
        ]
        
        // Send logs to main app via MMWormhole
        wormhole.passMessageObject(logData as NSDictionary, identifier: logIdentifier)
    }
    
    /// Debug level log
    static func debug(_ message: String, file: String = #file, function: String = #function, line: Int = #line) {
        shared.log(message, type: .debug, file: file, function: function, line: line)
    }
    
    /// Info level log
    static func info(_ message: String, file: String = #file, function: String = #function, line: Int = #line) {
        shared.log(message, type: .info, file: file, function: function, line: line)
    }
    
    /// Warning level log
    static func warning(_ message: String, file: String = #file, function: String = #function, line: Int = #line) {
        shared.log(message, type: .warning, file: file, function: function, line: line)
    }
    
    /// Error level log
    static func error(_ message: String, file: String = #file, function: String = #function, line: Int = #line) {
        shared.log(message, type: .error, file: file, function: function, line: line)
    }
}

