//
//  HelperOptimizedDisplayMacQuery.swift
//  CrossShareHelper
//
//  Helper version of OptimizedDisplayMacQuery without HelperClient dependencies
//

import Foundation
import CoreGraphics
import AppKit

class HelperOptimizedDisplayMacQuery {
    private static let sharedInstance = HelperOptimizedDisplayMacQuery()
    private var timers: [Timer] = []
    var foundMacAddress = false
    private let displayManager = CrossShareVcpCtrl()
    private let logger = CSLogger.shared
    
    public var macToDisplayID: [String: CGDirectDisplayID] = [:]
    public var displayIDToMac: [CGDirectDisplayID: String] = [:]
    
    private init() {}
    
    class func shared() -> HelperOptimizedDisplayMacQuery {
        return sharedInstance
    }
    
    func getDisplayID(forMac mac: String) -> CGDirectDisplayID? {
        return macToDisplayID[mac]
    }
    
    func getMacAddress(forDisplayID displayID: CGDirectDisplayID) -> String? {
        return displayIDToMac[displayID]
    }
    
    private func updateMacMapping(mac: String, displayID: CGDirectDisplayID) {
        macToDisplayID[mac] = displayID
        displayIDToMac[displayID] = mac
        logger.log("Updated MAC mapping: \(mac) <-> \(displayID)", level: .info)
    }
    
    func queryDisplay(displayID: CGDirectDisplayID, displayName: String) {
        logger.log("Querying display: \(displayName) (ID: \(displayID))", level: .info)
        if(self.foundMacAddress){
            stopAllTimers()
            return
        }
        if let macAddress = displayManager.getSmartMonitorMacAddr(for: displayID) {
            foundMacAddress = true
            stopAllTimers()
            handleMacAddressFound(mac: macAddress, displayID: displayID, displayName: displayName)
        } else {
            startRetryTimer(for: displayID, displayName: displayName)
        }
    }
    
    private func handleMacAddressFound(mac: String, displayID: CGDirectDisplayID, displayName: String) {
        logger.log("Successfully obtained MAC address: \(mac) for display: \(displayName)", level: .info)
        updateMacMapping(mac: mac, displayID: displayID)
        
        GoCallbackManager.shared.updateDisplayMapping(mac: mac, displayID: displayID)
        GoCallbackManager.shared.setCurrentDIASMac(mac)
        
        GoServiceBridge.shared.setDIASID(diasID: mac) { [weak self] success, error in
            if success {
                self?.logger.log("Successfully set DIAS ID in Go service", level: .info)
                // Store the DIAS display ID when successfully set
                HelperDisplayManager.shared.setCurrentDIASDisplayID(displayID)
                // Get theme code and update config
                self?.getThemeAndUpdateConfig(mac: mac,displayID: displayID)
            } else {
                self?.logger.log("Failed to set DIAS ID: \(error ?? "Unknown"), but request may be queued", level: .warn)
            }
        }
//        stopTimer(for: displayID)
    }
    
    /// Get theme code from monitor and update config file
    private func getThemeAndUpdateConfig(mac: String, displayID: CGDirectDisplayID) {
        let themeCode = getThemeCode(displayID: displayID)
        logger.log("Retrieved theme code: \(themeCode) for MAC: \(mac)", level: .info)
        updateAppConfig(themeCode: themeCode)
    }
    
    /// Get theme code from displayID using CrossShareVcpCtrl
    private func getThemeCode(displayID: CGDirectDisplayID) -> String {
        if let themeCode = displayManager.getCustomerThemeCode(for: displayID) {
            let customerIdString = String(themeCode.customerId)
            logger.log("Got theme code from monitor - customerId: \(customerIdString), styleId: \(themeCode.styleId)", level: .info)
            return customerIdString
        } else {
            logger.log("Failed to get theme code for displayID: \(displayID)", level: .warn)
            return "0"
        }
    }
    
    /// Update app config file with theme code (only if changed)
    private func updateAppConfig(themeCode: String) {
        let config = SharedDataManager.shared.loadConfig() ?? SharedDataManager.shared.createDefaultConfig()
        let currentCustomerID = config.uiTheme.customerID
        logger.log("Theme code changed: \(currentCustomerID) → \(themeCode)", level: .info)
        var tconfig = config
        tconfig.uiTheme.customerID = themeCode
        SharedDataManager.shared.saveConfig(tconfig)
        
        logger.info("currentCustomerID:\(currentCustomerID) themeCode:\(themeCode) ")
        let themeInfoData: [String: Any] = [
            "customerId": themeCode,
            "isInited": tconfig.uiTheme.isInited,
        ]
        if currentCustomerID == themeCode {
            GoCallbackManager.shared.handleThemeInfoUpdate(themeInfoData)
        }else{
            restartMainApp()
        }
    }
    
    /// Restart the main CrossShare application
    private func restartMainApp() {
        logger.log("Terminating main CrossShare application...", level: .info)
        
        // 使用命令行方式终止进程，避免 crash
        let process = Process()
        process.executableURL = URL(fileURLWithPath: "/usr/bin/killall")
        process.arguments = ["CrossShare"]
        
        do {
            try process.run()
            process.waitUntilExit()
            
            let exitCode = process.terminationStatus
            if exitCode == 0 {
                self.logger.log("Main app terminated successfully (exit code: \(exitCode))", level: .info)
            } else {
                self.logger.log("killall exit code: \(exitCode) (process may not be running)", level: .warn)
            }
            
            // 等待一秒后重新启动主应用
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
                self.logger.log("Launching main app...", level: .info)
                self.launchMainApp(bundleID: BundleIdentifiers.mainApp)
            }
            
        } catch {
            self.logger.log("Failed to execute killall: \(error.localizedDescription)", level: .error)
        }
    }
    
    /// Launch the main CrossShare application
    private func launchMainApp(bundleID: String) {
        let workspace = NSWorkspace.shared
        
        // 优先从 /Applications 目录查找应用
        let applicationsPath = "/Applications/CrossShare.app"
        let appURL = URL(fileURLWithPath: applicationsPath)
        
        if FileManager.default.fileExists(atPath: applicationsPath) {
            // 应用在 /Applications 目录下，直接启动
            self.logger.log("Found app at: \(applicationsPath)", level: .info)
            launchApplication(at: appURL, workspace: workspace)
        } else {
            // 在 /Applications 目录未找到，尝试使用 bundle ID 查找
            self.logger.log("App not found at \(applicationsPath), searching by bundle ID...", level: .warn)
            
            if let foundURL = workspace.urlForApplication(withBundleIdentifier: bundleID) {
                self.logger.log("Found app at: \(foundURL.path)", level: .info)
                launchApplication(at: foundURL, workspace: workspace)
            } else {
                logger.log("Could not find main app with bundle ID: \(bundleID)", level: .error)
            }
        }
    }
    
    /// Helper method to launch application at given URL
    private func launchApplication(at appURL: URL, workspace: NSWorkspace) {
        let configuration = NSWorkspace.OpenConfiguration()
        configuration.activates = true
        
        workspace.openApplication(at: appURL, configuration: configuration) { app, error in
            if let error = error {
                self.logger.log("Failed to launch main app: \(error.localizedDescription)", level: .error)
            } else {
                self.logger.log("Main app launched successfully at: \(appURL.path)", level: .info)
            }
        }
    }
    
    private func startRetryTimer(for displayID: CGDirectDisplayID, displayName: String) {
        logger.log("Starting retry timer for display: \(displayName)", level: .info)
        
//        var retryCount = 0
//        let maxRetries = 5
        
        let timer = Timer(timeInterval: 2.0, repeats: true) { [weak self] timer in
            guard let strongSelf = self else {
                timer.invalidate()
                return
            }
            
//            retryCount += 1
//            
//            if retryCount == 3 {
//                strongSelf.logger.log("Forcing display refresh after \(retryCount) retries", level: .info)
//                HelperDisplayManager.shared.forceCheckAllDisplaysForDIAS()
//            }
            
            if let mac = strongSelf.displayManager.getSmartMonitorMacAddr(for: displayID) {
                strongSelf.handleMacAddressFound(mac: mac, displayID: displayID, displayName: displayName)
                self?.foundMacAddress = true
                self?.stopAllTimers()
//                timer.invalidate()
            } else {
//                if retryCount >= maxRetries {
//                    strongSelf.logger.log("Max retries reached for display: \(displayName)", level: .warn)
//                    timer.invalidate()
//                }
            }
        }
        
        RunLoop.main.add(timer, forMode: .common)
        timers.append(timer)
    }
    
    private func stopTimer(for displayID: CGDirectDisplayID) {
        timers.removeAll { !$0.isValid }
    }
    
    func stopAllTimers() {
        timers.forEach { $0.invalidate() }
        timers.removeAll()
    }
    
    deinit {
        stopAllTimers()
    }
}
