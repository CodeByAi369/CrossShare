//
//  AppDelegate.swift
//  CrossShare
//
//  Created by user00 on 2025/3/5.
//

import Cocoa
import AVFoundation
import Foundation
import os.log
import ServiceManagement
import CoreGraphics

func displayReconfigurationCallback(display: CGDirectDisplayID, flags: CGDisplayChangeSummaryFlags, userInfo: UnsafeMutableRawPointer?) {
    // 全局函数中也可以直接使用 logger
    logger.debug("Display reconfiguration detected (display: \(display), flags: \(flags.rawValue))")
}

class AppDelegate: NSObject, NSApplicationDelegate {
    
    var window: NSWindow!
    var mainViewController: MainHomeViewController!
    var splashViewController: SplashViewController!
    let mouseMonitor = MouseMonitor.shared
    var safeMode = false
    
    func macOS10() -> Bool {
        if !DEBUG_MACOS10, #available(macOS 11.0, *) {
            return false
        } else {
            return true
        }
    }
    
    // MARK: - Window Setup
    /// Setup window with splash screen - 500x600
    private func setupWindowWithSplash() {
        // Create window with splash size - 500x600
        let splashRect = NSRect(x: 0, y: 0, width: 600, height: 500)
        window = NSWindow(
            contentRect: splashRect,
            styleMask: [.borderless], // Borderless for splash screen
            backing: .buffered,
            defer: false
        )
        
        // Configure window properties for splash
        window.backgroundColor = .clear  // Transparent background for rounded corners
        window.center() // Center on screen
        window.minSize = NSSize(width: 600, height: 500) // Set minimum size
        window.isMovable = true  // Allow window to be moved
        window.isMovableByWindowBackground = true  // Allow dragging by window background
        window.level = .floating // Keep on top during splash
        window.isOpaque = false  // Must be false to show rounded corners
        window.hasShadow = true
        
        // Add rounded corners to window itself
        if let contentView = window.contentView {
            contentView.wantsLayer = true
            contentView.layer?.cornerRadius = 10  // macOS standard window corner radius
            contentView.layer?.masksToBounds = true
        }
        
        // Add rounded corners and shadow effect to window
        window.contentView?.layer?.cornerRadius = 10
        window.contentView?.layer?.masksToBounds = true
        
        // Create splash view controller
        splashViewController = SplashViewController()
        
        // Set completion handler
        splashViewController.onSplashComplete = { [weak self] in
            self?.transitionToMainView()
        }
        
        // Set as window's content view controller
        window.contentViewController = splashViewController
        
        // Ensure rounded corners take effect
        DispatchQueue.main.async {
            self.window.contentView?.wantsLayer = true
            self.window.contentView?.layer?.cornerRadius = 10
            self.window.contentView?.layer?.masksToBounds = true
        }
        
        // Show window
        window.makeKeyAndOrderFront(nil)
        
        // Activate application (ensure window is frontmost)
        NSApp.activate(ignoringOtherApps: true)
    }
    
    /// Setup main window - 800x600 (original method, kept for quick debugging)
    func setupMainWindow() {
        // Create window - 800x600
        let windowRect = NSRect(x: 0, y: 0, width: 800, height: 600)
        window = NSWindow(
            contentRect: windowRect,
            styleMask: [.titled, .closable, .miniaturizable, .resizable],
            backing: .buffered,
            defer: false
        )
        
        // Configure window properties
        window.title = "CrossShare"
        window.center() // Center on screen
        window.minSize = NSSize(width: 1000, height: 800) // Set minimum size
        window.delegate = self // Set window delegate
        
        // Create main view controller
        mainViewController = MainHomeViewController()
        
        // Set as window's content view controller
        window.contentViewController = mainViewController
        
        // Show window
        window.makeKeyAndOrderFront(nil)
        
        // Activate application (ensure window is frontmost)
        NSApp.activate(ignoringOtherApps: true)
    }
    
    /// Transition from splash view to main view
    private func transitionToMainView() {
        // Create main view controller
        mainViewController = MainHomeViewController()
        
        // Change window style mask to normal window
        window.styleMask = [.titled, .closable, .miniaturizable, .resizable]
        window.level = .normal
        window.isMovable = true
        
        // Update window properties
        window.title = "CrossShare"
        window.minSize = NSSize(width: 1000, height: 800) // Set minimum size
        window.delegate = self // Set window delegate
        
        // Resize and reposition window to main size - 800x600
        let mainRect = NSRect(x: 0, y: 0, width: 800, height: 600)
        window.setFrame(mainRect, display: true, animate: false)  // No animation
        window.center() // Center again after resize
        
        // Switch to main view controller
        window.contentViewController = mainViewController
        
        // Force window appearance update to fix title bar color
        window.invalidateShadow()
        window.display()
        window.makeKeyAndOrderFront(nil)
        
        // Force appearance refresh
        if let contentView = window.contentView {
            contentView.needsDisplay = true
        }
        splashViewController = nil
    }
    

    func applicationDidFinishLaunching(_ aNotification: Notification) {
        startRecordLog()
        // Load configuration file
        loadConfigAndDecideStartup()
        // Start all services
        launchCrossShareHelper()
    }
    
    private func startRecordLog(){
        CSLogger.configure(processName: "App")
        // 根据编译模式设置日志级别
        #if DEBUG
        CSLogger.shared.setLogLevel(level: 0) // Debug 模式：显示所有日志（包括 debug）
        #else
        CSLogger.shared.setLogLevel(level: 1) // Release 模式：只显示 info 及以上
        #endif
        
        logger.info("========== CrossShare Application Started ==========")
        logger.info("Version: \(Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "Unknown")")

    }
    
    // MARK: - Config Loading
    
    /// Load config file and decide startup flow
    private func loadConfigAndDecideStartup() {
        let appConfig = SharedDataManager.shared.loadConfig()
        if let config = appConfig, config.uiTheme.isInitedBool {
            setupMainWindow()
        } else {
            setupWindowWithSplash()
        }
    }
    
    /// Start all services (called after main window is shown)
    private func launchCrossShareHelper() {
        CGDisplayRegisterReconfigurationCallback(displayReconfigurationCallback, nil)
        
        NSWorkspace.shared.notificationCenter.addObserver(
            self, 
            selector: #selector(sleepNotification), 
            name: NSWorkspace.willSleepNotification, 
            object: nil
        )
        NSWorkspace.shared.notificationCenter.addObserver(
            self, 
            selector: #selector(wakeNotification), 
            name: NSWorkspace.didWakeNotification, 
            object: nil
        )
        
        // Check and request background running permissions on startup
        LoginItemManager.shared.checkAndRequestLoginItemPermissionIfFirstLaunch()
        LoginItemManager.shared.checkHelperStatus()
        
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
            let helperEnabled = LoginItemManager.shared.isLoginItemEnabled
            let helperRunning = HelperCommunication.shared.isHelperRunning
            
            logger.debug("Helper enabled: \(helperEnabled), Helper running: \(helperRunning)")
            
            if !helperRunning {
                logger.warn("Helper not running, attempting to install/start...")
                #if DEBUG
                logger.debug("Attempting to launch Helper directly...")
                HelperCommunication.shared.launchHelper { launchSuccess in
                    if launchSuccess {
                        logger.info("Helper launched successfully")
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                            self.connectToHelperAndStartServices()
                        }
                    } else {
                        logger.warn("Direct launch failed, attempting to install Helper...")
                        HelperCommunication.shared.installHelper { success in
                            if success {
                                logger.info("Helper install succeeded")
                            } else {
                                logger.error("Helper install failed")
                            }
                            if success {
                                DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                                    self.connectToHelperAndStartServices()
                                }
                            }
                        }
                    }
                }
                #else
                HelperCommunication.shared.installHelper { success in
                    if success {
                        logger.info("Helper install succeeded")
                    } else {
                        logger.error("Helper install failed")
                    }
                    if success {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                            self.connectToHelperAndStartServices()
                        }
                    }
                }
                #endif
            } else {
                self.connectToHelperAndStartServices()
            }
        }
        
        checkAndInstallDaemonIfNeeded()
        
        HelperCommunication.shared.notifyHelperAppStatus(isActive: true)
        HelperConnectionMonitor.shared.startMonitoring()
        // Record the location information of the main process log.
        logger.debug("App log directory: \(getLogPath().path)")
        logger.debug("App log file: \(logger.getLogFilePath())")
#if DEBUG
        // 在DEBUG模式下, 使主线程的 unCaughtException 不被自动捕获,触发崩溃逻辑,方便定位问题.(默认逻辑不会崩溃,只是打印 log).
        UserDefaults.standard.register(defaults: ["NSApplicationCrashOnExceptions":true])
        
        print("Helper log location: \(getLogPath().path)")
        print("To view Helper logs, run: tail -f \(HelperLogViewer.shared.getTodayLogFile()?.path ?? "no log file")")
#endif

    }
    
    func applicationWillTerminate(_ aNotification: Notification) {
        HelperConnectionMonitor.shared.stopMonitoring()
    }
    
    func applicationSupportsSecureRestorableState(_ app: NSApplication) -> Bool {
        return true
    }
    
    func applicationShouldHandleReopen(_ sender: NSApplication, hasVisibleWindows flag: Bool) -> Bool {
        // When Dock icon is clicked, show window if not visible
        if !flag {
            window?.makeKeyAndOrderFront(nil)
        }
        return true
    }
    
    @objc private func sleepNotification() {
        logger.info("System going to sleep - preparing DDC services")
        // Store current state before sleep
    }
    
    @objc private func wakeNotification() {
        logger.info("System waking up - reinitializing DDC services")
    }
    
    private func connectToHelperAndStartServices() {
        logger.info("Connecting to Helper and starting services...")
        
        HelperClient.shared.connect { success, error in
            DispatchQueue.main.async {
                if success {
                    logger.info("HelperClient connected successfully")
                    
                    P2PServiceManager.shared.checkServiceStatus { isRunning, info in
                        DispatchQueue.main.async {
                            if isRunning {
                                logger.info("P2P service is running in Helper")
                                if let info = info {
                                    logger.debug("Service info: \(info)")
                                }
                            } else {
                                logger.warn("P2P service is not running in Helper")
                            }
                        }
                    }
                } else {
                    logger.error("Failed to connect to Helper: \(error ?? "Unknown error")")
                }
            }
        }
    }
    
    private func checkAndInstallDaemonIfNeeded() {
        let installFlag = "/tmp/crossshare-needs-daemon-install"
        let validationFlag = "/tmp/crossshare-needs-daemon-validation"
        
        if FileManager.default.fileExists(atPath: installFlag) {
            logger.info("Installing Launch Daemon...")
            installLaunchDaemon()
            try? FileManager.default.removeItem(atPath: installFlag)
        } else if FileManager.default.fileExists(atPath: validationFlag) {
            logger.info("Validating Launch Daemon...")
            validateLaunchDaemon()
            try? FileManager.default.removeItem(atPath: validationFlag)
        }
    }
    
    private func installLaunchDaemon() {
        let bundlePath = Bundle.main.bundlePath 
        
        let scriptPath = "\(bundlePath)/../../install-daemon.sh"
        
        DispatchQueue.global(qos: .background).async {
            let task = Process()
            task.launchPath = "/bin/bash"
            task.arguments = [scriptPath, "--install"]
            
            let pipe = Pipe()
            task.standardOutput = pipe
            task.standardError = pipe
            
            do {
                try task.run()
                task.waitUntilExit()
                
                let data = pipe.fileHandleForReading.readDataToEndOfFile()
                let output = String(data: data, encoding: .utf8) ?? ""
                
                DispatchQueue.main.async {
                    if task.terminationStatus == 0 {
                        logger.info("Launch Daemon installed successfully")
                        if !output.isEmpty {
                            logger.debug("Install output: \(output)")
                        }
                    } else {
                        logger.error("Launch Daemon installation failed: \(task.terminationStatus)")
                        if !output.isEmpty {
                            logger.error("Install error: \(output)")
                        }
                    }
                }
            } catch {
                DispatchQueue.main.async {
                    logger.error("Failed to run daemon installation: \(error)")
                }
            }
        }
    }
    
    private func validateLaunchDaemon() {
        let bundlePath = Bundle.main.bundlePath
        
        let scriptPath = "\(bundlePath)/../../install-daemon.sh"
        
        DispatchQueue.global(qos: .background).async {
            let task = Process()
            task.launchPath = "/bin/bash"
            task.arguments = [scriptPath, "--dry-run"]
            
            let pipe = Pipe()
            task.standardOutput = pipe
            task.standardError = pipe
            
            do {
                try task.run()
                task.waitUntilExit()
                
                let data = pipe.fileHandleForReading.readDataToEndOfFile()
                let output = String(data: data, encoding: .utf8) ?? ""
                
                DispatchQueue.main.async {
                    logger.info("Launch Daemon validation result:")
                    if !output.isEmpty {
                        logger.debug("\(output)")
                    }
                }
            } catch {
                DispatchQueue.main.async {
                    logger.error("Failed to run daemon validation: \(error)")
                }
            }
        }
    }
}

// MARK: - NSWindowDelegate
extension AppDelegate: NSWindowDelegate {
    func windowShouldClose(_ sender: NSWindow) -> Bool {
        // QQ-like behavior: hide window instead of quitting app when close button is clicked
        sender.orderOut(nil)
        return false // Return false to prevent actual window closure
    }
    
    func windowWillClose(_ notification: Notification) {
        logger.debug("Window will close")
    }
}
