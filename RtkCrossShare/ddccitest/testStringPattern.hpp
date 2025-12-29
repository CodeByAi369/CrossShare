#include <string>
#include <iostream>
#include <vector>
#include "utils.h"
#include "strUtils.h"
#include "typeDefine.h"

using namespace std;

const std::vector<std::string> testVcpStringPatterns = {
    // origin
    "vcp(02 04 05 08 0B 0C 10 12 14(04 05 08 0B) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF)"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case1
    "aavcp(02 04 05 08 0B 0C 10 12 14(04 05 08 0B) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF)"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case2
    "vcp (02 04 05 08 0B 0C 10 12 14(04 05 08 0B) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF)"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case3
    "vcp( 02 04 05 08 0B 0C 10 12 14(04 05 08 0B) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF)"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case4
    "vcp(02 04 05 08 0B 0C 10 12 14 (04 05 08 0B) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF)"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case5
    "vcp(02 04 05 08 0B 0C 10 12 14( 04 05 08 0B) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF)"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case6
    "vcp(02 04 05 08 0B 0C 10 12 14(04 05 08 0B ) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF)"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case7
    "vcp(02 04 05 08 0B 0C 10 12 14(04 05 08 0B ) 16 18 1A 52 60(01 03 11) 62 8D(01 02) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF )"
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))",
    // case8
    "vcp(02 04 05 08 0B 0C 10 12 14(04 05 08 0B) 16 18 1A 52 60( 01 03 11 ) 62 8D( 01 02 ) AC AE B2 B6 "
    "C0 C6 C8 C9 CA(01 02) CC(01 02 03 04 05 06 09 0A 0B 0D 0E 0F 12 14 1A 1E 1F 20) D6(01 05) DF  ) "
    "mswhql(1)mccs_ver(2.1)asset_eep(32)mpu_ver(1.02))"
};

void unitTest()
{
    bool pass = true;
    for (int i = 0 ; i < testVcpStringPatterns.size()-1; i++)
    {
        VcpCodeStringVectorMap vcpMap1 = GetVcpCodeStrMap(testVcpStringPatterns[i]);
        VcpCodeStringVectorMap vcpMap2 = GetVcpCodeStrMap(testVcpStringPatterns[i+1]);

        if (vcpMap1 != vcpMap2) {
            std::cout << "pattern[" << i << "] is not match to pattern[" << i+1 << "]" << endl;
            DumpVcpStrMap(vcpMap1);
            DumpVcpStrMap(vcpMap2);
            pass = false;
            break;
        }
    }
    std::cout << "test: " << (pass? "Pass" : "Fail") << endl;
}