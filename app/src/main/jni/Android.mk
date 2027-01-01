LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE    := opus_edisound
LOCAL_SRC_FILES := opus_bridge.c
LOCAL_LDLIBS    := -llog -landroid

# If building with bundled libopus and libopusfile:
# LOCAL_STATIC_LIBRARIES := opus opusfile
# include $(BUILD_SHARED_LIBRARY)
# $(call import-module,opus)
# $(call import-module,opusfile)

include $(BUILD_SHARED_LIBRARY)
