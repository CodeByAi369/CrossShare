#include <iostream>
#include <sstream>
#include <string>
#include <vector>
#include <array>
#include <map>
#include <iomanip>
#include <functional>
#include "strUtils.h"
#include "utils.h"
#include "displayUtils.h"
#include "crossShareDefine.h"
#include "crossShareVcpCtrl.h"
#include "testStringPattern.hpp"

using namespace std;

constexpr size_t kTestCmdCount = 5;

const std::array<std::string, kTestCmdCount> kCrossShareTestCmdInfo = {
    "Get MAC address",
    "Query the authorization status of the Client index",
    "Get TvSource Info",
    "Update Mouse Posistion",
    "CrossShare Cmd Profiling Test"
};

struct Record {
    double maxDuration = 0;
    std::string maxDurationCmd = "";
};

bool MacAddrCmdProfilingTest(const HANDLE& hMonitor, const ConfigData& config, Record& badRecord)
{
    bool ret = false;
    bool bTimeOut = false;

    std::array<unsigned char, 6> macAddr = {};
    ExecutionTimer timer("GetSmartMonitorMacAddr");
    ret = GetSmartMonitorMacAddr(hMonitor, macAddr);
    double duration = timer.Stop();
    bTimeOut = (duration > config.timeOutCriteria);
    if (duration > badRecord.maxDuration) {
        badRecord.maxDurationCmd = "GetSmartMonitorMacAddr";
        badRecord.maxDuration = duration;
    }

    if (!ret || bTimeOut || config.mac != macAddr) {
        std::cerr << "GetSmartMonitorMacAddr " << "error: " << ret << std::endl;
        DumpMacAddr(macAddr);
    }
    return ret;
}

bool AuthCmdProfilingTest(const HANDLE& hMonitor, const ConfigData& config, Record& badRecord)
{
    bool ret = false;
    bool bTimeOut = false;
    unsigned char result;
    DWORD testClientIdx = 0xabcd;
    ExecutionTimer timer("QuerySmartMonitorAuthStatus");
    ret = QuerySmartMonitorAuthStatus(hMonitor, testClientIdx, result);
    double duration = timer.Stop();
    bTimeOut = (duration > config.timeOutCriteria);
    if (duration > badRecord.maxDuration) {
        badRecord.maxDurationCmd = "QuerySmartMonitorAuthStatus";
        badRecord.maxDuration = duration;
    }

    if (!ret || bTimeOut || result != 0x01) {
        std::cerr << "QuerySmartMonitorAuthStatus " << "error: " << ret << "Auth: 0x" << std::hex << std::setw(2) << std::setfill('0') << static_cast<int>(result) << std::endl;
    }
    return ret;
}

bool PortInfoCmdProfilingTest(const HANDLE& hMonitor, const ConfigData& config, Record& badRecord)
{
    bool ret = false;
    bool bTimeOut = false;
    unsigned char source = 0, port = 0;
    ExecutionTimer timer("GetConnectedPortInfo");
    ret = GetConnectedPortInfo(hMonitor, source, port);
    double duration = timer.Stop();
    bTimeOut = (duration > config.timeOutCriteria);
    if (duration > badRecord.maxDuration) {
        badRecord.maxDurationCmd = "GetConnectedPortInfo";
        badRecord.maxDuration = duration;
    }
    if (!ret || source != config.connectedSrc || port != config.connectedPort || bTimeOut) {
        std::cerr << "Source: " << static_cast<int>(source) << ", port: " << static_cast<int>(port) << std::endl;
    }
    return ret;
}

const std::array<std::function<bool(const HANDLE&)>, kTestCmdCount> testFunctions = {
    // "Get MAC address"
    [](const HANDLE& hMonitor) {
        std::array<unsigned char, 6> macAddr = {};
        if (!GetSmartMonitorMacAddr(hMonitor, macAddr)) {
            return false;
        }
        DumpMacAddr(macAddr);
        return true;
    },
    // "Query the authorization status of the Client index"
        [](const HANDLE& hMonitor) {
        unsigned char result;
        DWORD testClientIdx = 0x0100;
        bool ret = QuerySmartMonitorAuthStatus(hMonitor, testClientIdx, result);
        if (ret) {
            std::cout << "Auth: 0x" << std::hex << std::setw(2) << std::setfill('0') << static_cast<int>(result) << std::endl;
        }
        return ret;
    },
    // "Get TvSource Info"
    [](const HANDLE& hMonitor) {
        unsigned char source = 0, port = 0;
        bool ret = GetConnectedPortInfo(hMonitor, source, port);
        if (ret) {
            std::cout << "Source: " << static_cast<int>(source) << ", port: " << static_cast<int>(port) << std::endl;
        }
        return ret;
    },
    // "Update Mouse Posistion"
    [](const HANDLE& hMonitor) {
        unsigned short width = 3840;
        unsigned short hight = 2160;
        short posX = 1234;
        short posY = 300;

        bool ret = UpdateMousePos(hMonitor, width, hight, posX, posY);

        if (!ret) {
            std::cerr << "UpdateMousePos fail" << std::endl;
        }
        return ret;
    },
    // "CrossShare Cmd Profiling Test"
    [](const HANDLE& hMonitor) {
        ConfigData config = {{} /*mac*/, 8 /*src*/, 0 /*port*/, 1000 /*rounds*/, 1000 /*timeout ms*/};

        if (readIniFile("config.ini", config)) {
            DumpMacAddr(config.mac);
            std::cout << "src: " << (int)config.connectedSrc << ", port: " << (int)config.connectedPort << endl;
            std::cout << "rounds: " << (int)config.testRounds << ", timeOut: " << config.timeOutCriteria << endl;
        } else {
            return false;
        }

        bool ret = true;
        bool bTimeOut = false;
        Record badRecord;
        for (int i = 0; i < config.testRounds; i++) {
            std::cout << "Round " << (int)i << endl;
            if (!MacAddrCmdProfilingTest(hMonitor, config, badRecord)) {
                ret = false;
                break;
            }

            if (!AuthCmdProfilingTest(hMonitor, config, badRecord)) {
                ret = false;
                break;
            }

            if (!PortInfoCmdProfilingTest(hMonitor, config, badRecord)) {
                ret = false;
                break;
            }
        }

        std::cout << "\nBad record: " << " Cmd: " << badRecord.maxDurationCmd << " take " << badRecord.maxDuration << " ms" << endl;
        return ret;
    }
};

int main() {
    // unitTest();

    std::vector<MonitorInfo> monitors = GetAllMonitors();

    if (monitors.empty()) {
        std::cerr << "No monitors found" << std::endl;
        return 1;
    }
    PrintMonitorInfo(monitors);

    while (true) {
        std::cout << "\nPlease select a monitor to query DDCCI (Enter 0 - " << monitors.size() - 1 << "), or enter -1 to exit: ";

        int choice;
        std::cin >> choice;

        if (choice == -1) {
            std::cout << "Exited selection mode." << std::endl;
            break;
        }

        if (choice < 0 || choice >= static_cast<int>(monitors.size())) {
            std::cout << "Invalid selection, please enter a number within the valid range." << std::endl;
            continue;
        }

        // Query information of the selected monitor
        if (monitors[choice].ddcciCapabilities == "") {
            std::cout << "This monitor does not support DDCCI" << std::endl;
            continue;
        }
        std::cout << "\nVCP Code Information for Monitor " << choice << ":" << std::endl;
        VcpCodeUIntVectorMap vcpOpCodeMap;
        if (!ExtractVcpCodeMap(monitors[choice].ddcciCapabilities, vcpOpCodeMap)) {
            continue;
        }
        DumpVcpHexMap(vcpOpCodeMap);
        const HANDLE& hTargetMonitor = monitors[choice].hPhysicalMonitor;
        while(true) {
            std::cout << "\nPlease select a CrossShare DDCCI CMD to test, or enter -1 to exit:\n";
            for (int i = 0; i < kCrossShareTestCmdInfo.size(); i++) {
                std::cout << i << ": " << kCrossShareTestCmdInfo[i] << endl;
            }

            std::cin >> choice;
            if (choice == -1) {
                std::cout << "Exited selection mode." << std::endl;
                break;
            }

            if (choice < 0 || choice >= static_cast<int>(kCrossShareTestCmdInfo.size())) {
                std::cout << "Invalid selection, please enter a number within the valid range." << std::endl;
                continue;
            }

            bool success = testFunctions[choice](hTargetMonitor);
            std::cout << "Test result: " << (success ? "PASS" : "FAIL") << std::endl;
        }

    }


    return 0;
}