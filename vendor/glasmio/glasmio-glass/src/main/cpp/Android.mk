# ZeroAgent's ndk-build port of the upstream CMake target (Apache-2.0).
LOCAL_PATH := $(call my-dir)
include $(CLEAR_VARS)
LOCAL_MODULE := glasmio_liquid_menu_sdf
LOCAL_SRC_FILES := liquid_menu_sdf.cpp
LOCAL_CPPFLAGS := -std=c++17 -O3 -fno-math-errno -ffp-contract=off -fvisibility=hidden -fvisibility-inlines-hidden
LOCAL_LDFLAGS := -Wl,-z,max-page-size=16384
include $(BUILD_SHARED_LIBRARY)
