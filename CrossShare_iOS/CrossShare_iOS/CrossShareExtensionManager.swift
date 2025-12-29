//
//  CrossShareExtensionManager.swift
//  CrossShare_iOS
//
//  Created by ts on 2025/1/20.
//

import Foundation
import MMWormhole

/// Singleton class for managing Share Extension log transmission
/// Uses MMWormhole to listen for log messages sent from Share Extension and records them to the main app's logging system
class CrossShareExtensionManager {
    
    static let shared = CrossShareExtensionManager()
    
    private let wormhole: MMWormhole
    private let logIdentifier = "crossShareExtension.log"
    private let appGroupId: String
    private let directoryName = "crossShareExtension"
    
    private init() {
        // Get App Group ID from UserDefaults
        appGroupId = UserDefaults.groupId
        
        // Initialize MMWormhole with App Group ID and directory name
        wormhole = MMWormhole(applicationGroupIdentifier: appGroupId, optionalDirectory: directoryName)
        
        Logger.info("[CrossShareExtensionManager] Initialized with App Group: \(appGroupId), Directory: \(directoryName)")
        
        // Start listening for log messages
        startListening()
    }
    
    /// Start listening for log messages sent from Share Extension
    private func startListening() {
        wormhole.listenForMessage(withIdentifier: logIdentifier) { [weak self] messageObject in
            guard let self = self else { return }
            
            // Process received log messages
            if let logData = messageObject as? [String: Any] {
                self.handleLogMessage(logData)
            } else if let logString = messageObject as? String {
                // Compatible with string format logs
                self.handleLogString(logString)
            } else {
                Logger.warning("[CrossShareExtensionManager] Received unknown log message format: \(String(describing: messageObject))")
            }
        }
        
        Logger.info("[CrossShareExtensionManager] Started listening for log messages from Share Extension")
    }
    
    /// Handle log messages (dictionary format)
    private func handleLogMessage(_ logData: [String: Any]) {
        guard let message = logData["message"] as? String else {
            Logger.warning("[CrossShareExtensionManager] Log message missing 'message' field")
            return
        }
        
        let logType = logData["type"] as? String ?? "INFO"
        let file = logData["file"] as? String ?? "ShareViewController.swift"
        let function = logData["function"] as? String ?? "unknown"
        let line = logData["line"] as? Int ?? 0
        
        // Record to main app's logging system based on log type
        switch logType.uppercased() {
        case "DEBUG":
            Logger.debug("[ShareExtension] \(message)", file: file, function: function, line: line)
        case "INFO":
            Logger.info("[ShareExtension] \(message)", file: file, function: function, line: line)
        case "WARNING":
            Logger.warning("[ShareExtension] \(message)", file: file, function: function, line: line)
        case "ERROR":
            Logger.error("[ShareExtension] \(message)", file: file, function: function, line: line)
        default:
            Logger.info("[ShareExtension] \(message)", file: file, function: function, line: line)
        }
    }
    
    /// Handle log messages (string format)
    private func handleLogString(_ logString: String) {
        Logger.info("[ShareExtension] \(logString)")
    }
    
    /// Stop listening for log messages
    func stopListening() {
        wormhole.stopListeningForMessage(withIdentifier: logIdentifier)
        Logger.info("[CrossShareExtensionManager] Stopped listening for log messages")
    }
    
    deinit {
        stopListening()
    }
}

